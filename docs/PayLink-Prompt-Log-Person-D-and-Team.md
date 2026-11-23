# PayLink – Phase 1 AI Prompt Log

**Log Owner:** Person D – Design & Documentation Lead  
**Project:** PayLink – Bill Payment and Wallet Backend

> This file contains Person D's two entries and spaces for the other team members. Keep the prompts and summaries truthful: edit them if the actual AI conversation or final decision was different.

## Person D – Design & Documentation Lead

### D-01 – Understanding the Refund Workflow

**Task:** Understand the difference between refunding a failed payment and requesting a refund for a completed payment.

**Prompt:**

> In PayLink, what is the difference between a failed payment refund and a refund request for a completed payment? Explain the steps and payment status changes in simple terms. Follow the project requirements.

**AI Response Summary:**

AI explained that these are two different workflows:
- If the biller rejects a payment, the payment becomes `Failed`. The wallet hold is released, and then the payment becomes `Refunded`.
- If a customer requests a refund for a completed payment (FR-27), the system creates a separate `RefundRequest` for Support to review. The original payment stays `Completed`.

**Verdict:** Fixed.

**Reason:** An earlier explanation mixed up the two refund cases. We reviewed the project requirements and clarified that a completed payment must not be changed to `Refunded` just because a refund was requested. The two workflows were then documented separately.

**Improved Prompt:**

> Explain these two cases separately: (1) a biller rejects a payment and the wallet hold is released, and (2) a customer requests a refund for a completed payment under FR-27. For each case, state who starts the process, what happens to the wallet hold, and what happens to the original payment status. Do not combine the two workflows.

**Final Outcome:** The failed-payment refund and the completed-payment refund are treated as separate workflows in the design.

---

### D-02 – Reviewing the ER Diagram

**Task:** Check the main entities and relationships in the PayLink ER Diagram.

**Prompt:**

> I am designing the ER diagram for PayLink, a bill-payment and wallet system. Review the entities and relationships in my diagram against the project requirements. Point out missing or unclear relationships, and explain any suggested changes simply. Do not add features that are not required.

**AI Response Summary:**

AI helped review the database design by checking whether the entities and relationships support the main PayLink features, such as customers, wallets, payments, ledger entries, billers, refunds, notifications, and reconciliation. It also highlighted that the ER Diagram should be compared with the Domain Class Diagram before it is finalized.

**Verdict:** Fixed / Under Review.

**Reason:** The diagram is a draft. Suggested changes must be checked against the project requirements and Person C's Domain Class Diagram before the team approves the final version.

**Improved Prompt (if needed):** Not required unless the review identifies a specific incorrect or unclear relationship. If changes are made, record the actual follow-up prompt here.

**Final Outcome:** The ER Diagram is kept as a draft until the consistency review with the Domain Class Diagram is complete.

---

## Person A – Requirements & Product Lead

### A-01
- **Task:**
- **Prompt:**
- **AI Response Summary:**
- **Verdict (Accepted / Fixed / Rejected):**
- **Reason:**

### A-02
- **Task:**
- **Prompt:**
- **AI Response Summary:**
- **Verdict (Accepted / Fixed / Rejected):**
- **Reason:**

---

## Person B – Quality & DevOps Lead

### B-01
- **Task:**
- **Prompt:**
- **AI Response Summary:**
- **Verdict (Accepted / Fixed / Rejected):**
- **Reason:**

### B-02
- **Task:**
- **Prompt:**
- **AI Response Summary:**
- **Verdict (Accepted / Fixed / Rejected):**
- **Reason:**

---

## Person C – Architecture Lead

### C-01
- **Task:**
- **Prompt:**
- **AI Response Summary:**
- **Verdict (Accepted / Fixed / Rejected):**
- **Reason:**

### C-02
- **Task:**
- **Prompt:**
- **AI Response Summary:**
- **Verdict (Accepted / Fixed / Rejected):**
- **Reason:**

---

## Final Checklist

- [ ] Each team member has added at least 2 entries.
- [ ] The team has at least 8 entries in total (2 per person).
- [ ] At least 2 entries genuinely show an incorrect or incomplete first AI answer and the improved prompt used to fix it.
- [ ] Each entry has an honest verdict and reason.
- [ ] The team has checked that all summaries match the actual AI responses.
