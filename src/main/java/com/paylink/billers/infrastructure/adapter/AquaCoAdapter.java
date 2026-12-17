package com.paylink.billers.infrastructure.adapter;

import com.paylink.billers.domain.exception.BillerUnavailableException;
import com.paylink.billers.domain.model.BillerContracts;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryResult;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.billers.infrastructure.http.BillerHttpClient;
import com.paylink.billers.infrastructure.http.BillerHttpClient.HttpResult;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.util.Money;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** Adapter for AquaCo (water): SOAP-style XML over HTTP. Faults arrive as HTTP 200. */
@Component
public class AquaCoAdapter implements BillerAdapter {

  private static final String NOT_FOUND_CODE = "AQ-301";
  private static final Map<String, String> REASONS =
      Map.of(
          "AQ-101", "ACCOUNT_NOT_FOUND",
          "AQ-201", "AMOUNT_ABOVE_BILL",
          "AQ-202", "BILL_ALREADY_PAID");

  private final BillerHttpClient http;
  private final String baseUrl;

  /** Creates the adapter. */
  public AquaCoAdapter(
      BillerHttpClient http, @Value("${paylink.billers.aquaco.base-url}") String baseUrl) {
    this.http = http;
    this.baseUrl = baseUrl;
  }

  @Override
  public String billerCode() {
    return "AQUACO";
  }

  @Override
  public BillInquiryResult inquire(BillInquiryRequest request) {
    String account = requireInput(request.inputValues(), "account_number");
    Document document =
        parseXml(
            post(
                "/aquaco/inquiry",
                "<InquiryRequest><AccountNumber>"
                    + escape(account)
                    + "</AccountNumber></InquiryRequest>"));

    if (isFault(document)) {
      if ("AQ-101".equals(text(document, "Code"))) {
        throw new DomainExceptions.NotFoundRequestException("BILL_NOT_FOUND");
      }
      throw new BillerUnavailableException("AquaCo fault " + text(document, "Code"));
    }
    return new BillInquiryResult(Money.of(new BigDecimal(text(document, "AmountDue"))));
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    String xml =
        "<PaymentRequest><Reference>"
            + escape(request.reference())
            + "</Reference><AccountNumber>"
            + escape(requireInput(request.inputValues(), "account_number"))
            + "</AccountNumber><Amount>"
            + request.amount().amount().toPlainString()
            + "</Amount></PaymentRequest>";
    return call("/aquaco/payment", xml);
  }

  @Override
  public BillerPaymentResult queryStatus(String reference) {
    return call(
        "/aquaco/status", "<StatusRequest><Reference>" 
            + escape(reference) + "</Reference></StatusRequest>");
  }

  private BillerPaymentResult call(String path, String xml) {
    try {
      Document document = parseXml(post(path, xml));
      if (isFault(document)) {
        String code = text(document, "Code");
        if (NOT_FOUND_CODE.equals(code)) {
          return BillerPaymentResult.notFound();
        }
        return BillerPaymentResult.refused(
            REASONS.getOrDefault(code, BillerContracts.BILLER_REFUSED));
      }
      if ("PAID".equals(text(document, "Status"))) {
        return BillerPaymentResult.confirmed(text(document, "TransactionId"));
      }
      return BillerPaymentResult.timedOut();
    } catch (BillerUnavailableException exception) {
      return BillerPaymentResult.timedOut();
    }
  }

  private String post(String path, String xml) {
    HttpResult response = http.post(baseUrl + path, "text/xml", xml, Map.of());
    if (response.status() != 200) {
      throw new BillerUnavailableException("AquaCo answered " + response.status());
    }
    return response.body();
  }

  private Document parseXml(String body) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      return factory.newDocumentBuilder().parse(new InputSource(new StringReader(body)));
    } catch (ParserConfigurationException | SAXException | IOException exception) {
      throw new BillerUnavailableException("invalid AquaCo response", exception);
    }
  }

  private boolean isFault(Document document) {
    return "Fault".equals(document.getDocumentElement().getNodeName());
  }

  private String text(Document document, String tag) {
    NodeList nodes = document.getElementsByTagName(tag);
    return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent().trim();
  }

  private String escape(String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;");
  }
}