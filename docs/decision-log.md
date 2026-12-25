# AdmitFlow — Client Decision Log

Client: Ascent Academy Pvt. Ltd.
Client contact: Vikas Jain
Approved design baseline: Version 1.3
Implementation branch: task/week2-applications-documents

## 1. Confirmed decisions

| Topic | Status | Decision |
|---|---|---|
| Duplicate application identity | CONFIRMED | Student phone number identifies a duplicate within the same institution and academic session. |
| Phone normalization | CONFIRMED | Remove spaces, dashes and the country code before comparing phone numbers. Preserve the original submitted value separately. |
| Document verification | CONFIRMED | Any staff member with the ADMISSIONS role may verify or reject an uploaded document. |
| Document rejection | CONFIRMED | A reason is mandatory for every document rejection. |
| Document checklist | CONFIRMED CONSTRAINT | Keep the checklist configurable. Do not enforce any mandatory document list yet. |
| Scholarship amounts | CONFIRMED REQUIREMENT | Select only from the fixed approved catalogue. No free-text or manual amount entry anywhere. |
| Batch allocation | CONFIRMED DESIGN RULE | Allocate automatically to the least-filled eligible batch for each course. No manual assignment in the normal workflow. |
| Missing ASAT | CONFIRMED | A student without an ASAT score goes to the lowest batch of the course until the test is taken. |
| Course change | CONFIRMED | A course change is allowed within 15 days of the course start date, with fees adjusted. |

## 2. Open client decisions — do not implement assumptions

| Topic | Status | Restriction |
|---|---|---|
| Scholarship catalogue owner | OPEN | Do not assume an owner or treat one as approved. |
| Approved scholarship percentages/amounts | OPEN | Do not invent selectable catalogue values. |
| Scholarship tie-break rule | OPEN | No tie-break rule is approved. |
| Star and Regular batch interaction | OPEN | Do not assume interaction or allocation thresholds. |
| Sibling scholarship rate and eligibility | OPEN | Do not invent rates or eligibility evidence. |
| Post-ASAT reallocation trigger and approval | OPEN | Do not automatically move students after ASAT. |
| Course-change fee calculation and approving role | OPEN | Do not finalize an unapproved calculation or approver. |
| Round/category mapping to Ascent batches | OPEN | Do not invent platform mapping. |
| Parent multi-student account policy | OPEN | Do not assume account-linking permissions. |

## 3. Authorized implementation slice

On 25 December 2026, Vikas authorized implementation of:

1. Online application submission.
2. Document upload.
3. Staff document verification or rejection with a mandatory rejection reason.
4. Duplicate-application prevention using a database unique constraint and automated tests.

The authorization does not extend to scholarship processing, ASAT workflows, batch allocation, fee workflows, allotment, or other modules.

## 4. Technical safeguards to preserve

- Every application and document is institution-scoped.
- Cross-institution record access returns HTTP 404.
- Duplicate application protection is enforced by PostgreSQL, not only application-level validation.
- Store uploaded files outside the Git repository and outside publicly served directories.
- Do not log applicant personal data or document contents.
- Keep document review history auditable.
- Do not hard-delete application or document review records.
- Use synthetic data in tests.

## 5. Approval boundary

Design Version 1.3 remains approved.

The implementation authorization above applies only to the next development slice explicitly listed in Section 3. Further work requires additional written client approval.