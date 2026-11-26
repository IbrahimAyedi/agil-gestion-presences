# AGIL frontend governance

## Scope and language

- Work on the frontend application and the frontend documentation authorized for the task. Do not create, modify, or delete backend code, configuration, or data. The other developer owns the backend.
- Obtain approval from both developers for shared API contracts and business rules. Present architectural choices for human approval before adopting them.
- Use English for technical communication and French for academic documentation. Confirm French as the application UI language with the team before treating it as a requirement.

## Sources of truth

- Use the original approved project requirements, the approved PRD, the approved UX specifications, the approved API contract, and the approved Spec Kit specification, implementation plan, and tasks.
- Identify each item as a proposal, an approved decision, or verified implemented behavior. Cite the applicable artifact. Escalate conflicts between approved sources to the responsible developers before proceeding.

## AI workflow

- Use BMAD for business analysis, product requirements, UX, frontend architecture proposals, and targeted reviews.
- Use Spec Kit for the constitution, functional specifications, clarification, implementation planning, task decomposition, consistency analysis, approved implementation, and convergence verification. Use the approved Spec Kit `tasks.md` to track frontend implementation.
- Run only the authorized stage. Avoid overlapping workflows that produce competing specifications or task lists. Do not run automatic build workflows or full automatic implementation pipelines.

## Human approval gates

Record human approval before advancing through each relevant gate. Approval at one gate does not authorize the next.

1. Requirements approval.
2. Business rules approval from both developers.
3. Frontend stack approval.
4. API contract approval from both developers.
5. UX and frontend architecture approval.
6. Specification approval.
7. Implementation plan approval.
8. Implementation tasks approval.
9. Explicit implementation authorization.
10. Final human review before Git publication.

## Git governance

- Stay on `feature/frontend`. Preserve existing work. Do not create branches automatically, activate the Spec Kit Git extension, or create automatic commits.
- Obtain explicit authorization before staging, committing, pushing, merging, or creating a pull request. Check the intended files and exclusions before requesting publication approval.

## Quality and confidentiality

- Use synthetic student data only. Keep credentials, local profiles, private student information, and unapproved working artifacts out of public files, logs, and test output.
- Preserve maintainability, accessibility, and separation of concerns. Run the checks relevant to the authorized change. Report `PASS`, `FAIL`, `WARNING`, or `NOT VERIFIED` from evidence and never claim a test succeeded without observing its result.
