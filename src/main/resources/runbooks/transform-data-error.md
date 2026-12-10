# Bad source data broke the transform

## Summary
The {{job}} transform failed on the data itself: {{errorShort}}. {{recordsLoaded}} records were loaded{{watermarkNote}}. A rerun reads the same data and fails the same way, so a developer has to fix the transform or the data first.

## Fix steps
1. Do not rerun the job yet.
2. Assign this ticket to the developer who owns the {{job}} transform, with the failing value and column from the error.
3. The developer fixes the transform or the source data. In this demo, switching to the fixed transform is: `POST /faults/transactions-type-mismatch/off`.
4. Once the fix is in, rerun the job: `POST /jobs/{{job}}/run`.

## Verify
1. The new run shows SUCCEEDED in `GET /runs`.
2. `GET /target/{{job}}/count` rose by the records the new run read.

## Escalate if
- The value is valid and the transform is right: the source changed its format. Escalate to the owner of the source system.
