# PayLink Project

**Phase 1: Requirements Pack**

**Team members**

|                    |                |
|--------------------|----------------|
| **Student Name**   | **Student ID** |
| Tony Michael       | 20246030       |
| Antony Adel        | 20246023       |
| Philopateer Bassem | 20245042       |

# 1. Problem Summary

PayLink is an Egyptian company where people pay their electricity, water, mobile and internet bills from a digital wallet, using the mobile app or an agent's shop. Instead of waiting in a queue, a customer can pay from home in a few taps. PayLink earns a small service fee on every payment and shares part of that fee with the agents as commission.

The hard part is that PayLink holds other people's money between the moment the customer presses pay and the moment the biller confirms. During this time a lot can go wrong:

- The biller may be slow, refuse the payment, or confirm it twice.

- The phone may send the same request twice because the network is slow.

- Two payments may reach the same wallet at the same second.

If we handle these cases badly, a customer can be charged twice, or can pay for a bill that the biller never received. PayLink would lose money and the trust of its customers.

The system must therefore keep every wallet as a ledger with available and held balances, so that a balance is never overwritten. It must move each payment through one fixed life cycle: Initiated, FundsHeld, SentToBiller, Completed, Failed, Unknown, Rejected and Refunded. A payment in Unknown is never refunded automatically, because the biller may still have received it. Across its modules, the system must work with billers that use different formats, calculate fees and agent commissions, run fraud checks, notify customers with retries, and reconcile with the billers' settlement files every night. New billers must be addable without changing the other modules.

# 2. Stakeholders

A stakeholder is anyone who uses PayLink, is affected by it, or sets rules for it. Primary stakeholders use the system directly. Secondary stakeholders are affected by it or depend on it.

| **ID** | **Stakeholder**                              | **Type**  | **Role in the system**                                                                                  |
|--------|----------------------------------------------|-----------|---------------------------------------------------------------------------------------------------------|
| SH-1   | Customer                                     | Primary   | Registers, tops up the wallet, looks up bills and pays them from the app                                |
| SH-2   | Agent                                        | Primary   | Pays bills and tops up wallets for customers from a PayLink terminal, and earns commission              |
| SH-3   | Admin                                        | Primary   | Manages billers, services, fees and limits; views daily totals                                          |
| SH-4   | Support employee                             | Primary   | Searches payments, blocks and unblocks accounts, reviews reconciliation differences and refund requests |
| SH-5   | Billers (ElectroCo, AquaCo, TopUpNet, NetCo) | Secondary | Issue bills, receive payments and send daily settlement files                                           |
| SH-6   | PayLink management                           | Secondary | Owns the business and earns the service fees                                                            |
| SH-7   | Regulator                                    | Secondary | Oversees companies that hold customers' money                                                           |
| SH-8   | SMS and push provider                        | Secondary | Delivers receipts to customers                                                                          |

# 3. User Stories

There are 29 user stories, written with Given/When/Then acceptance criteria and grouped in three categories. Each story shows its priority, the functional requirement it covers and its actor (the actor IDs are the stakeholder IDs from section 2).

## Category 1: Wallet and Account (FR-1 to FR-5)

**US-1: Register an account**

Priority: Must \| Covers: FR-1 \| Actor: SH-1

*As a customer, I want to register, so that I can use PayLink.*

**Acceptance criteria:**

1. **Given** a new person with a valid name and phone number, **when** they register, **then** an account and a wallet with 0.00 EGP are created and the verification level is Basic.

2. **Given** a phone number that is already registered, **when** someone registers with it again, **then** the request is rejected with the reason "phone number already exists" and no second account is created.

**US-2: Upgrade a customer to verified**

Priority: Should \| Covers: FR-2 \| Actor: SH-3

*As an admin, I want to upgrade a customer to Verified, so that they get higher limits.*

**Acceptance criteria:**

1. **Given** a Basic customer with a daily limit of 5,000.00 EGP, **when** the admin upgrades them to Verified, **then** their daily limit becomes 30,000.00 EGP.

2. **Given** a customer who is already Verified, **when** the admin upgrades them again, **then** nothing changes and the system says "already verified".

**US-3: View balance and transaction history**

Priority: Must \| Covers: FR-3 \| Actor: SH-1

*As a customer, I want to see my available and held balance and my history, so that I know where my money is.*

**Acceptance criteria:**

1. **Given** a wallet with 500.00 EGP in total and a payment of 352.50 EGP in FundsHeld, **when** the customer opens the wallet, **then** the available balance is 147.50 EGP and the held balance is 352.50 EGP.

2. **Given** a customer with 3 transactions, **when** they open the history, **then** all 3 are listed, newest first, each with date, type and amount.

**US-4: Top up the wallet**

Priority: Must \| Covers: FR-4 \| Actor: SH-1, SH-2

*As a customer or an agent, I want to add money to a wallet by simulated card or agent cash, so that the customer can pay bills.*

**Acceptance criteria:**

1. **Given** a wallet with 100.00 EGP, **when** the customer tops up 200.00 EGP with a simulated card that is approved, **then** a ledger entry of +200.00 EGP is created and the available balance is 300.00 EGP.

2. **Given** a simulated card that is declined, **when** the customer tries to top up, **then** no ledger entry is created and the balance does not change.

3. **Given** an agent who received 500.00 EGP in cash, **when** the agent submits the top-up for the customer's wallet, **then** a ledger entry of +500.00 EGP is created with the agent recorded as the source.

**US-5: Ledger is the source of truth**

Priority: Must \| Covers: FR-5 \| Actor: SH-6

*As PayLink management, I want every balance change to be a ledger entry, so that balances are always correct and can be audited.*

**Acceptance criteria:**

1. **Given** a wallet whose only entry is +100.00 EGP, **when** 40.00 EGP is put on hold, **then** a new ledger entry is added and the old entry is not changed.

2. **Given** any wallet, **when** its available balance is requested, **then** it equals the sum of its ledger entries, and no operation can set a balance directly.

## Category 2: Payment Process, Biller and Fees (FR-6 to FR-18 and FR-24)

**US-6: Manage billers and services**

Priority: Must \| Covers: FR-6 \| Actor: SH-3

*As an admin, I want to add, edit and disable billers and services, so that the catalog stays up to date.*

**Acceptance criteria:**

1. **Given** an admin, **when** they add the biller ElectroCo with the service "electricity" (minimum 5.00 EGP, maximum 10,000.00 EGP), **then** it appears in the catalog as active.

2. **Given** an active biller, **when** the admin disables it, **then** customers cannot start new payments to it, and payments already in progress are not affected.

**US-7: See billers and required fields**

Priority: Must \| Covers: FR-7 \| Actor: SH-1

*As a customer, I want to see the billers and the fields each one needs, so that I know what to enter.*

**Acceptance criteria:**

1. **Given** 3 active billers and 1 disabled biller, **when** the customer opens the list, **then** only the 3 active billers are shown.

2. **Given** the customer selects ElectroCo, **when** the form opens, **then** it asks for "meter number"; for TopUpNet it asks for "phone number".

**US-8: Bill inquiry**

Priority: Must \| Covers: FR-8 \| Actor: SH-1

*As a customer, I want to see the amount, fee and total before paying, so that there are no surprises.*

**Acceptance criteria:**

1. **Given** an ElectroCo meter with a bill of 350.00 EGP, **when** the customer runs an inquiry, **then** the system shows amount 350.00 EGP, fee 2.50 EGP and total 352.50 EGP.

2. **Given** a meter number that does not exist, **when** the customer runs an inquiry, **then** a clear error is shown and no payment is created.

**US-9: Pay a bill from the wallet**

Priority: Must \| Covers: FR-9 \| Actor: SH-1

*As a customer, I want to pay a bill from my wallet, so that I do not have to queue.*

**Acceptance criteria:**

1. **Given** a wallet with 1,000.00 EGP and a bill of 350.00 EGP with a fee of 2.50 EGP, **when** the customer confirms the payment and ElectroCo confirms it, **then** the payment is Completed and the available balance is 647.50 EGP.

2. **Given** the payment is Completed, **when** the result is recorded, **then** the 2.50 EGP fee is credited to PayLink's fee income.

**US-10: Repeated request does not charge twice**

Priority: Must \| Covers: FR-10 (hard case 1) \| Actor: SH-1

*As a customer, I want a repeated request to be ignored, so that a slow network does not charge me twice.*

**Acceptance criteria:**

1. **Given** a payment created with idempotency key K1, **when** the app sends the same request with K1 again, **then** no new payment is created and the original result is returned.

2. **Given** key K1 was used, **when** the wallet is checked, **then** it was debited 352.50 EGP once, not 705.00 EGP.

**US-11: Payment follows the life cycle**

Priority: Must \| Covers: FR-11 \| Actor: SH-6

*As PayLink management, I want payments to follow only the allowed transitions, so that the state of a payment is always trustworthy.*

**Acceptance criteria:**

1. **Given** a payment in Initiated, **when** fraud checks pass and the wallet has enough funds, **then** it becomes FundsHeld; otherwise it becomes Rejected.

2. **Given** a payment in Completed, **when** something tries to change it to Failed, **then** the change is refused and the state stays Completed.

3. **Given** a payment in Unknown, **when** a refund is attempted directly, **then** it is refused, because only Failed can become Refunded.

**US-12: Hold funds and release them on failure**

Priority: Must \| Covers: FR-12 (hard case 3) \| Actor: SH-1

*As a customer, I want my money held before the biller is called and returned if the payment fails, so that I never lose money on a failed payment.*

**Acceptance criteria:**

1. **Given** a wallet with 1,000.00 EGP and a payment total of 352.50 EGP, **when** the payment is accepted, **then** 352.50 EGP moves from available to held before the request is sent to the biller.

2. **Given** AquaCo refuses the payment with an error code, **when** the answer arrives, **then** the payment becomes Failed, the hold is released and the payment becomes Refunded, the available balance returns to 1,000.00 EGP, and the customer gets an SMS with a clear reason.

**US-13: Timeout becomes Unknown and is re-queried**

Priority: Must \| Covers: FR-13 (hard case 2) \| Actor: SH-1

*As a customer, I want a slow biller not to cost me money, so that I am safe while PayLink finds out what happened.*

**Acceptance criteria:**

1. **Given** ElectroCo answers after 12 seconds, **when** the 10-second timeout passes, **then** the payment becomes Unknown, the customer is told "being processed", and the money stays held.

2. **Given** a payment in Unknown, **when** it is re-queried after 1, 5 and 15 minutes and the biller confirms at the 5-minute query, **then** the payment becomes Completed and the hold becomes a final charge.

3. **Given** a payment still Unknown after the 3 re-queries, **when** no answer has come, **then** it waits for reconciliation and is never refunded automatically.

**US-14: Asynchronous callback from TopUpNet**

Priority: Must \| Covers: FR-14 (hard case 6) \| Actor: SH-5

*As a biller, I want PayLink to accept my callback and ignore duplicates, so that each payment is processed once.*

**Acceptance criteria:**

1. **Given** a TopUpNet payment in SentToBiller, **when** a callback with "success" arrives, **then** the payment becomes Completed.

2. **Given** the payment is already Completed, **when** a second "success" callback arrives, **then** it is ignored and logged, and the customer is charged once.

**US-15: Support billers with different formats**

Priority: Must \| Covers: FR-15 (hard case 8) \| Actor: SH-6

*As PayLink management, I want billers with different formats and a simple way to add new ones, so that the business can grow without risk.*

**Acceptance criteria:**

1. **Given** ElectroCo (REST/JSON), AquaCo (XML) and TopUpNet (asynchronous), **when** a customer pays each of them, **then** each payment works through its own adapter and the customer sees the same flow.

2. **Given** a new biller must be added, **when** the team adds its integration and configuration, **then** no file in the other modules is changed, which we check with a code diff.

**US-16: Calculate fees**

Priority: Must \| Covers: FR-16 \| Actor: SH-1

*As a customer, I want the fee to follow the published rules, so that I pay the correct amount.*

**Acceptance criteria:**

1. **Given** an electricity or water bill, **when** the fee is calculated, **then** it is 2.50 EGP.

2. **Given** a mobile top-up of 100.00 EGP, **when** the fee is calculated, **then** it is 1.50 EGP (1.5%); for a top-up of 50.00 EGP it is 1.00 EGP (the minimum). For an internet bill of 150.00 EGP it is 2.00 EGP, and for 250.00 EGP it is 4.00 EGP.

3. **Given** a promotion on AquaCo from 1 to 7 December, **when** a customer pays an AquaCo bill on 3 December, **then** the fee is 0.00 EGP; on 8 December it is 2.50 EGP.

**US-17: Agent pays for a customer and earns commission**  
Priority: Should \| Covers: FR-17 \| Actor: SH-2  
As an agent, I want to pay a bill from my wallet for a customer who gives me cash, so that I can serve customers who have no account or app and earn commission.

Acceptance criteria:

1.  **Given** an agent with 1,000.00 EGP in their wallet and a customer who gives 352.50 EGP in cash for an electricity bill of 350.00 EGP with a fee of 2.50 EGP, **when** the agent pays and the payment becomes Completed, **then** 352.50 EGP is charged to the agent's wallet, 1.00 EGP (40% of the fee) is credited to the agent's wallet, and the agent's available balance is 648.50 EGP.

2.  **Given** the same payment ends as Failed, **when** the hold is released, **then** the agent's wallet returns to 1,000.00 EGP and no commission is credited.

3.  **Given** an agent whose wallet has 200.00 EGP, **when** they try to pay a total of 352.50 EGP, **then** the payment becomes Rejected because of insufficient funds.

**US-18: Reject payments above the limits**

Priority: Must \| Covers: FR-18 \| Actor: SH-6

*As PayLink management, I want payments outside the limits to be rejected with a clear reason, so that risk stays under control.*

**Acceptance criteria:**

1. **Given** a payment of 10,500.00 EGP, **when** it is submitted, **then** it becomes Rejected with the reason "above the maximum single payment of 10,000.00 EGP"; a payment of 4.00 EGP is rejected for being below the minimum of 5.00 EGP.

2. **Given** a Basic customer who already completed 4,800.00 EGP of payments today, **when** they pay 300.00 EGP, **then** the payment is Rejected with the reason "daily limit of 5,000.00 EGP exceeded". Failed and Rejected payments do not count toward the limit.

**US-19: Two payments at the same moment**

Priority: Must \| Covers: FR-9, FR-5 (hard case 4) \| Actor: SH-1

*As a customer, I want the balance never to go negative, so that simultaneous payments cannot overspend my wallet.*

**Acceptance criteria:**

1. **Given** a wallet with 400.00 EGP available, **when** two payments of 352.50 EGP arrive at the same moment, **then** one becomes FundsHeld and the other becomes Rejected.

2. **Given** both requests have been processed, **when** the wallet is checked, **then** the available balance is 47.50 EGP and is never below 0.00 EGP.

**US-20: Edit fees and limits without redeploying**

Priority: Should \| Covers: FR-24 \| Actor: SH-3

*As an admin, I want to change fee and limit values without redeploying, so that business changes are quick.*

**Acceptance criteria:**

1. **Given** the electricity fee is 2.50 EGP, **when** the admin changes it to 3.00 EGP, **then** the next payment uses 3.00 EGP without restarting the system.

2. **Given** the admin changes a value, **when** the change is saved, **then** an audit record shows who changed it, when, and the old and new values.

## Category 3: Support and Admin, Notifications, Refund, Fraud and Reconciliation (FR-19 to FR-23 and FR-25 to FR-28)

**US-21: Block fast repeated payments**

Priority: Should \| Covers: FR-19 \| Actor: SH-6

*As PayLink management, I want accounts that pay too fast to be blocked, so that fraud is limited.*

**Acceptance criteria:**

1. **Given** a customer made 5 payments in 60 seconds, **when** they submit a 6th, **then** it is Rejected and the account is blocked for 10 minutes.

2. **Given** the account was blocked, **when** 10 minutes have passed, **then** the customer can pay again.

**US-22: Search a payment**

Priority: Must \| Covers: FR-20 \| Actor: SH-4

*As a support employee, I want to search a payment by its reference, so that I can help a customer.*

**Acceptance criteria:**

1. **Given** a payment with reference PL-1001, **when** support searches it, **then** the payment is shown with every state change and its time.

2. **Given** a reference that does not exist, **when** support searches it, **then** the system says "payment not found".

**US-23: Block and unblock an account**

Priority: Should \| Covers: FR-21 \| Actor: SH-4

*As a support employee, I want to block and unblock an account, so that I can stop suspicious activity.*

**Acceptance criteria:**

1. **Given** an active account, **when** support blocks it, **then** new payments from it are Rejected with the reason "account blocked".

2. **Given** a blocked account, **when** support unblocks it, **then** the customer can pay again, and both actions are written to the audit log.

**US-24: Notify on completion and failure**

Priority: Must \| Covers: FR-22 \| Actor: SH-1

*As a customer, I want an SMS and a push message about my payment, so that I know the result.*

**Acceptance criteria:**

1. **Given** a payment becomes Completed, **when** the result is recorded, **then** the customer receives an SMS and a push message with the amount and the reference.

2. **Given** a payment becomes Failed, **when** the result is recorded, **then** the customer receives an SMS with a clear reason.

**US-25: Retry failed notifications**

Priority: Should \| Covers: FR-23 (hard case 5) \| Actor: SH-6

*As PayLink management, I want a notification failure never to stop a payment, so that customers are not hurt by a provider problem.*

**Acceptance criteria:**

1. **Given** the SMS provider is down, **when** a payment completes, **then** the payment still becomes Completed.

2. **Given** an SMS fails to send, **when** the system retries, **then** it tries 3 times and then marks the message "undelivered".

**US-26: Audit log**

Priority: Must \| Covers: FR-25 \| Actor: SH-7

*As a regulator, I want every money movement and admin action recorded, so that I can check who did what.*

**Acceptance criteria:**

1. **Given** a top-up of 200.00 EGP, **when** it is saved, **then** an audit record stores who did it, when, and why.

2. **Given** an admin disables a biller, **when** the change is saved, **then** an audit record stores the admin, the time and the change.

**US-27: Daily reconciliation report**

Priority: Should \| Covers: FR-26 (hard case 7) \| Actor: SH-4

*As a support employee, I want a daily report comparing our records with the biller's settlement file, so that I can find differences.*

**Acceptance criteria:**

1. **Given** an ElectroCo settlement file with 100 payments and 100 matching PayLink payments, **when** reconciliation runs, **then** the report shows 0 differences.

2. **Given** the file lists a payment that PayLink has as Failed, **when** reconciliation runs, **then** the difference is flagged in the report for support to review, and the payment state is not changed automatically.

3. **Given** a payment in Unknown that the file lists as paid, **when** reconciliation runs, **then** the payment becomes Completed.

**US-28: Refund a completed payment**

Priority: Could \| Covers: FR-27 \| Actor: SH-1, SH-4

*As a customer, I want to request a refund of a completed payment, so that I can get money back for a mistake.*

**Acceptance criteria:**

1. **Given** a Completed payment, **when** the customer requests a refund, **then** a refund request is created as "pending" and no money moves yet.

2. **Given** a pending refund request, **when** support approves it, **then** a refund record and a compensating ledger entry for the approved amount are created, and the payment stays Completed.

**US-29: Daily totals**

Priority: Could \| Covers: FR-28 \| Actor: SH-3

*As an admin, I want to see daily totals, so that I can follow the business.*

**Acceptance criteria:**

1. **Given** a day with Completed payments, **when** the admin opens the daily totals, **then** the system shows total payments, fees earned, commissions paid and failures per biller.

2. **Given** a day with no payments, **when** the admin opens the daily totals, **then** all values are 0.00 EGP and 0 failures.

# 4. Non-Functional Requirements

We chose six measurable non-functional requirements. Each has a number that the tests or reports will show.

**NFR-1: Correctness**

- **Priority:** Must

- **Requirement:** The system never charges a customer twice and never lets a wallet go negative.

- **Measure:** 0 double charges and 0 negative balances in the duplicate-request and concurrency tests.

- **How to verify:** Automated tests for hard cases 1, 4 and 6. Example: two payments of 352.50 EGP arrive together on a 400.00 EGP wallet, and the final balance is 47.50 EGP.

- **Related stories:** US-10, US-14, US-19.

**NFR-2: Performance**

- **Priority:** Should

- **Requirement:** The system handles the busiest day of the month.

- **Measure:** 100 payments per second, sustained for 1 minute, against the mock billers.

- **How to verify:** A load test, with the result shown in the Phase 2 report.

- **Related stories:** US-9.

**NFR-3: Resilience**

- **Priority:** Must

- **Requirement:** An outage at one biller does not stop payments to the other billers.

- **Measure:** With AquaCo switched off, 100% of valid ElectroCo payments in the test still complete.

- **How to verify:** An integration test that makes one mock biller fail on purpose while payments to the others continue.

- **Related stories:** US-13, US-15.

**NFR-4: Modifiability**

- **Priority:** Must

- **Requirement:** Adding a new biller changes only the Biller Integration module and configuration.

- **Measure:** 0 files changed in the other modules (Accounts and Wallet, Payment Processing, Fees and Commissions, Notifications).

- **How to verify:** A code diff when the new biller is added. The same check is used for the ElectroCo v2 change in Phase 2.

- **Related stories:** US-15.

**NFR-5: Auditability**

- **Priority:** Must

- **Requirement:** Every money movement and every admin action can be traced.

- **Measure:** 100% of money movements and admin actions have an audit record with who, when and why.

- **How to verify:** A test that counts ledger entries and admin actions and checks that each has a matching audit record.

- **Related stories:** US-20, US-23, US-26.

**NFR-6: Testability**

- **Priority:** Must

- **Requirement:** The domain logic is well covered by automated tests.

- **Measure:** At least 70% line coverage on domain logic, reported by the CI pipeline on every push.

- **How to verify:** The coverage report in the GitHub Actions workflow. The build fails if coverage falls below 70%.

- **Related stories:** All stories, since each acceptance criterion becomes a test.

# 5. Priorities

We gave every user story and every non-functional requirement a priority using three levels: Must, Should and Could. The priority tells the team what to build first and what to drop if time runs out. We copied the priority of each functional requirement from the project brief.

## 5.1 Meaning of the levels

| **Priority** | **Meaning**                                    | **Example**                                              |
|--------------|------------------------------------------------|----------------------------------------------------------|
| **Must**     | The system is not acceptable without it.       | Pay a bill (FR-9); no double charge (FR-10)              |
| **Should**   | Important, but payments still work without it. | Upgrade to verified (FR-2); velocity block (FR-19)       |
| **Could**    | Nice to have, built only if there is time.     | Refund a completed payment (FR-27); daily totals (FR-28) |

## 5.2 Our rule

We marked a requirement as Must when a payment cannot be correct or safe without it, for example the hold, the idempotency key and the ledger. We marked it Should when it improves control or convenience but payments still work without it, and Could when it only adds reporting or extra service.

## 5.3 Priority of each user story

| **ID** | **User story**                                 | **Covers**               | **Priority** |
|--------|------------------------------------------------|--------------------------|--------------|
| US-1   | Register an account                            | FR-1                     | **Must**     |
| US-2   | Upgrade a customer to verified                 | FR-2                     | **Should**   |
| US-3   | View balance and transaction history           | FR-3                     | **Must**     |
| US-4   | Top up the wallet                              | FR-4                     | **Must**     |
| US-5   | Ledger is the source of truth                  | FR-5                     | **Must**     |
| US-6   | Manage billers and services                    | FR-6                     | **Must**     |
| US-7   | See billers and required fields                | FR-7                     | **Must**     |
| US-8   | Bill inquiry                                   | FR-8                     | **Must**     |
| US-9   | Pay a bill from the wallet                     | FR-9                     | **Must**     |
| US-10  | Repeated request does not charge twice         | FR-10 (hard case 1)      | **Must**     |
| US-11  | Payment follows the life cycle                 | FR-11                    | **Must**     |
| US-12  | Hold funds and release them on failure         | FR-12 (hard case 3)      | **Must**     |
| US-13  | Timeout becomes Unknown and is re-queried      | FR-13 (hard case 2)      | **Must**     |
| US-14  | Asynchronous callback from TopUpNet            | FR-14 (hard case 6)      | **Must**     |
| US-15  | Support billers with different formats         | FR-15 (hard case 8)      | **Must**     |
| US-16  | Calculate fees                                 | FR-16                    | **Must**     |
| US-17  | Agent pays for a customer and earns commission | FR-17                    | **Should**   |
| US-18  | Reject payments above the limits               | FR-18                    | **Must**     |
| US-19  | Two payments at the same moment                | FR-9, FR-5 (hard case 4) | **Must**     |
| US-20  | Edit fees and limits without redeploying       | FR-24                    | **Should**   |
| US-21  | Block fast repeated payments                   | FR-19                    | **Should**   |
| US-22  | Search a payment                               | FR-20                    | **Must**     |
| US-23  | Block and unblock an account                   | FR-21                    | **Should**   |
| US-24  | Notify on completion and failure               | FR-22                    | **Must**     |
| US-25  | Retry failed notifications                     | FR-23 (hard case 5)      | **Should**   |
| US-26  | Audit log                                      | FR-25                    | **Must**     |
| US-27  | Daily reconciliation report                    | FR-26 (hard case 7)      | **Should**   |
| US-28  | Refund a completed payment                     | FR-27                    | **Could**    |
| US-29  | Daily totals                                   | FR-28                    | **Could**    |

## 5.4 Summary of user stories

| **Priority** | **Number of stories** |
|--------------|-----------------------|
| **Must**     | 20                    |
| **Should**   | 7                     |
| **Could**    | 2                     |
| **Total**    | 29                    |

The priority of each non-functional requirement is shown in section 4.

# 6. Ambiguities and Decisions

| **\#**                    | **Ambiguity or question**                                                                                                                                                                                                                                                          | **Decision**                                                                                                                                                                                                                                                                                                                                                                                | **Stories**  |
|---------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------|
| 1                         | The brief says Completed is a final state, but FR-27 lets a customer ask for a refund of a completed payment.                                                                                                                                                                      | A refund of a Completed payment is a separate refund record with a compensating ledger entry. The payment stays Completed, and only a Failed payment becomes Refunded.                                                                                                                                                                                                                      | US-28, US-11 |
| 2                         | A payment can break the single-payment limit (5.00 to 10,000.00 EGP) and the daily limit (5,000.00 EGP Basic, 30,000.00 EGP Verified) at the same time, for example a Basic customer paying 10,500.00 EGP. The brief asks for "a clear reason" but does not say which one to show. | The single-payment limits are checked first, then the daily limit. The payment becomes Rejected with the first reason that fails, so the example above shows "above the maximum single payment of 10,000.00 EGP". Both checks use the payment amount only, without the fee.                                                                                                                 | US-18        |
| 3                         | The brief blocks an account after more than 5 payments in 60 seconds, but does not say what counts as a payment, or what happens to payments already in progress.                                                                                                                  | Every new payment attempt counts, including attempts that end as Rejected. A repeated request with the same idempotency key is not a new payment, so it does not count. When the 6th attempt arrives, it becomes Rejected with the reason "too many payments", the account is blocked for 10 minutes, and then it is unblocked automatically. Payments already in progress are not stopped. | US-21        |
| 4  | Is the daily limit checked against the amount only, or the amount plus the fee?                                                                                                                                                                                                    | The amount only, without the fee.                                                                                                                                                                                                                                                                                                                                                           | US-18        |
| 5  | Does the agent earn commission if the payment fails or is refunded?                                                                                                                                                                                                                | No. Commission (40% of the fee) is credited only when the payment is Completed.                                                                                                                                                                                                                                                                                                             | US-17        |
| 6  | During a promotion the fee is 0. What happens to the agent commission?                                                                                                                                                                                                             | The commission is 40% of 0.00 EGP, so it is 0.00 EGP.                                                                                                                                                                                                                                                                                                                                       | US-16, US-17 |
| 7  | What does the customer see while a payment is Unknown?                                                                                                                                                                                                                             | The message "being processed", and the money stays held.                                                                                                                                                                                                                                                                                                                                    | US-13        |
| 8  | What happens to a payment that is still Unknown after the 3 re-queries (1, 5 and 15 minutes)?                                                                                                                                                                                      | It waits for reconciliation. It is never refunded automatically, because the biller may still have received it.                                                                                                                                                                                                                                                                             | US-13, US-27 |
| 9  | When an agent pays on behalf of a customer, whose wallet is charged? The brief does not say.                                                                                                                                                                                       | The agent's wallet is charged. The customer gives cash to the agent and does not need an account or the app. The agent's wallet also receives the commission (40% of the fee) when the payment is Completed.                                                                                                                                                                                | US-17        |
| 10 | Does the regulator use the system directly?                                                                                                                                                                                                                                        | No. The regulator only reviews the audit records.                                                                                                                                                                                                                                                                                                                                           | US-26        |
