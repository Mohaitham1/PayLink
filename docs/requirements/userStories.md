# PayLink -- Person D User Stories (Phase 1)

**Role:** Person D -- Design & Documentation Lead\
**Scope:** FR-22 to FR-28\
**Deliverable:** `docs/requirements/stories-D.md`

------------------------------------------------------------------------

## User Story Coverage

The seven assigned Functional Requirements are covered by **six user
stories**. FR-22 and FR-23 are combined because they describe one
related customer-facing capability: receiving payment notifications and
handling unsuccessful notification delivery. FR-24 to FR-28 remain
separate because each represents a distinct system capability or user
goal.

  -----------------------------------------------------------------------
  Functional Requirement              Covered by
  ----------------------------------- -----------------------------------
  FR-22 -- Customer receives SMS and  US-D01
  push notifications on payment       
  completion and failure              

  FR-23 -- Failed notifications are   US-D01
  retried 3 times, then marked        
  undelivered                         

  FR-24 -- Admin edits fee and limit  US-D02
  values without redeployment         

  FR-25 -- Every money movement and   US-D03
  Admin action is written to an audit 
  log                                 

  FR-26 -- System produces a daily    US-D04
  reconciliation report from a        
  settlement file                     

  FR-27 -- Customer requests a refund US-D05
  of a completed payment; Support     
  approves it                         

  FR-28 -- Admin views daily totals   US-D06
  per biller                          
  -----------------------------------------------------------------------

------------------------------------------------------------------------

## US-D01: Receive Payment Notifications

  Field           Value
  --------------- ------------------------------
  **Story ID**    US-D01
  **Source FR**   FR-22, FR-23
  **Priority**    Must (FR-22); Should (FR-23)
  **Module**      Notifications

**Story:** As a Customer, I want to receive SMS and push notifications
when my payment is completed or fails, so that I know the result of my
payment.

**Acceptance criteria:**

**AC-1 (successful payment):**

-   **Given** a customer's payment has reached the `Completed` state
-   **When** the system processes the confirmed payment result
-   **Then** the system sends the customer an SMS and a push
    notification stating that the payment was completed.

**AC-2 (failed payment):**

-   **Given** a customer's payment has reached the `Failed` state
-   **When** the system processes the confirmed payment result
-   **Then** the system sends the customer an SMS and a push
    notification stating that the payment failed.

**AC-3 (notification delivery failure):**

-   **Given** a notification cannot be delivered because its provider is
    unavailable
-   **When** the initial delivery attempt fails
-   **Then** the system retries sending that notification three times
    and marks it as `Undelivered` if all three retries fail.

**Notes / assumptions:**

-   The retry rule is applied to failed notifications as stated in
    FR-23. The initial delivery attempt is followed by three retry
    attempts.
-   A notification delivery failure does not change the payment status.
    For example, a payment that has completed remains `Completed` even
    if its SMS cannot be delivered. This follows Hard Case 5 in the
    brief.
-   The story does not add a new notification channel or change the
    payment lifecycle.

------------------------------------------------------------------------

## US-D02: Update Fees and Payment Limits

  Field           Value
  --------------- -------------------------------------
  **Story ID**    US-D02
  **Source FR**   FR-24
  **Priority**    Should
  **Module**      Fees and Commissions / Fraud Checks

**Story:** As an Admin, I want to edit fee and payment limit values
without redeploying the application, so that business rules can be
updated without requiring a new software deployment.

**Acceptance criteria:**

**AC-1 (successful configuration update):**

-   **Given** the Admin is authorized to update fee and payment limit
    settings
-   **When** the Admin changes a fee or payment limit value and saves
    the update
-   **Then** the system saves the new value and uses it in subsequent
    fee calculations or payment limit checks without redeploying the
    application.

**AC-2 (unsaved change):**

-   **Given** the Admin has changed a fee or payment limit value but has
    not saved the change
-   **When** a payment is processed
-   **Then** the system continues to use the last saved configuration
    value.

**Notes / assumptions:**

-   The configurable values must remain consistent with the business
    rules in Section 2.6 of the brief.
-   This story does not introduce new fee rules or payment limits.

------------------------------------------------------------------------

## US-D03: Record Financial and Administrative Activities

  -----------------------------------------------------------------------
  Field                               Value
  ----------------------------------- -----------------------------------
  **Story ID**                        US-D03

  **Source FR**                       FR-25

  **Priority**                        Must

  **Module**                          Accounts and Wallet / relevant
                                      modules performing Admin actions
  -----------------------------------------------------------------------

**Story:** As an authorized Admin, I want every money movement and
administrative action to be recorded in an audit log, so that system
activities can be traced and reviewed.

**Acceptance criteria:**

**AC-1 (financial movement):**

-   **Given** a money movement occurs in the system, such as a wallet
    top-up, payment charge, hold release, refund, or agent commission
    credit
-   **When** the system records the financial movement
-   **Then** an audit log record is created containing the movement
    details, its date and time, and the responsible actor or system
    process.

**AC-2 (Admin action):**

-   **Given** an Admin performs an action, such as editing a fee or
    payment limit or managing a biller
-   **When** the system successfully applies the action
-   **Then** an audit log record is created containing the Admin
    responsible, the action performed, the affected item, and the date
    and time.

**Notes / assumptions:**

-   The audit log supports traceability and does not replace the
    financial ledger.
-   The ledger remains the record used to calculate wallet balances, as
    required by FR-5.
-   The Auditability quality target in the brief requires every money
    movement to have an audit record containing who, when, and why.

------------------------------------------------------------------------

## US-D04: Generate a Daily Reconciliation Report

  Field           Value
  --------------- ----------------
  **Story ID**    US-D04
  **Source FR**   FR-26
  **Priority**    Should
  **Module**      Reconciliation

**Story:** As a Support Employee, I want the system to produce a daily
reconciliation report using a biller's settlement file and PayLink's
payment records, so that I can identify and review differences between
them.

**Acceptance criteria:**

**AC-1 (daily report generation):**

-   **Given** a settlement file for the day is available
-   **When** the system runs the daily reconciliation process
-   **Then** the system compares the settlement file with PayLink's
    payment records and produces a report showing any differences found.

**AC-2 (mismatch found):**

-   **Given** the settlement file lists a payment as successful while
    PayLink records the same payment as `Failed`
-   **When** the reconciliation process compares the two records
-   **Then** the system flags the difference in the reconciliation
    report for Support to review and does not automatically change the
    payment status.

**Notes / assumptions:**

-   The mismatch behavior follows Hard Case 7 in the brief.
-   The report is produced from the settlement file and PayLink's
    records; no additional report format or export feature is assumed.

------------------------------------------------------------------------

## US-D05: Request a Refund for a Completed Payment

  Field           Value
  --------------- ---------------------
  **Story ID**    US-D05
  **Source FR**   FR-27
  **Priority**    Could
  **Module**      Accounts and Wallet

**Story:** As a Customer, I want to request a refund for a completed
payment, so that Support can review my request and approve the refund
when appropriate.

**Acceptance criteria:**

**AC-1 (submit refund request):**

-   **Given** the customer has a payment with status `Completed`
-   **When** the customer submits a refund request for that payment
-   **Then** the system records the request and makes it available to
    Support for review.

**AC-2 (refund approved):**

-   **Given** a refund request for a completed payment is available for
    review
-   **When** a Support Employee approves the request
-   **Then** the system processes the approved refund and records the
    returned money as a financial movement in the ledger.

**Notes / assumptions:**

-   FR-27 concerns a refund request for a payment that has already
    reached `Completed`. It is different from the automatic release of a
    hold when a payment reaches `Failed`.
-   **Design decision:** `Completed` remains a final state of the
    original payment, as specified in Section 2.5. An approved FR-27
    refund is recorded as a separate refund transaction linked to the
    original completed payment, rather than adding an unlisted
    transition out of `Completed`. This allows the refund capability
    without violating the payment state lifecycle.
-   The refund must be approved by Support before it is processed, as
    required by FR-27.

------------------------------------------------------------------------

## US-D06: View Daily Totals for Each Biller

  Field           Value
  --------------- ----------------
  **Story ID**    US-D06
  **Source FR**   FR-28
  **Priority**    Could
  **Module**      Reconciliation

**Story:** As an Admin, I want to view daily payment totals, fees
earned, commissions paid, and failures for each biller, so that I can
monitor the daily activity and financial results of each biller.

**Acceptance criteria:**

**AC-1 (view biller totals):**

-   **Given** payment, fee, commission, and failure records are
    available for the selected day
-   **When** the Admin requests the daily totals
-   **Then** the system displays the daily payment totals, fees earned,
    commissions paid, and failures for each biller.

**AC-2 (totals separated by biller):**

-   **Given** records are available for more than one biller on the
    selected day
-   **When** the Admin views the daily totals
-   **Then** the system displays each biller's figures separately and
    does not combine figures from different billers.

**Notes / assumptions:**

-   The report contains the four measures explicitly listed in FR-28.
-   No additional dashboard, chart, export, or filtering requirements
    are introduced.

------------------------------------------------------------------------

## Coverage Checklist

-   [x] FR-22 is covered by US-D01.
-   [x] FR-23 is covered by US-D01.
-   [x] FR-24 is covered by US-D02.
-   [x] FR-25 is covered by US-D03.
-   [x] FR-26 is covered by US-D04.
-   [x] FR-27 is covered by US-D05.
-   [x] FR-28 is covered by US-D06.
-   [x] Every story has a Story ID, Source FR, Priority, and Module.
-   [x] Every story uses the `As a... I want... so that...` format.
-   [x] Every story has Given / When / Then acceptance criteria,
    including a success case and a failure or edge case.
-   [x] Priorities match the Functional Requirements table in the
    project brief.
-   [x] The stories preserve the payment lifecycle and the business
    rules stated in the brief.
