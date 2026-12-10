# Load stopped partway: resume, don't rerun

## Summary
The {{job}} job stopped on page {{failedPage}} of {{totalPages}} after {{failedAttempts}} attempts ({{errorShort}}). Pages through {{lastPageLoaded}} are already loaded, {{recordsLoaded}} records. This job appends, so a full rerun would load those records twice.

## Fix steps
1. Do not rerun the job in full.
2. Confirm the source API is responding. In this demo: `POST /faults/fdic-timeout/off`.
3. Resume from page {{resumeFromPage}}: `POST /jobs/{{job}}/run?fromPage={{resumeFromPage}}`.

## Verify
1. The resume run shows SUCCEEDED in `GET /runs`.
2. `GET /target/{{job}}/count` equals the source's total, with no duplicates.

## Escalate if
- The resume run times out on page {{resumeFromPage}} again: the source is still unhealthy. Escalate to the owner of the source system.
