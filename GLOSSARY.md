# JobTracker

A personal tracker for the jobs a person has applied to, and what has happened with each one since.

## Language

**Job Application**:
One attempt by a **User** to get a specific position at a specific company, tracked from the moment they apply.
_Avoid_: Application, job, app, opportunity

**Applied On**:
The date and time the **User** applied for a **Job Application**, as they record it, always expressed in UTC.
_Avoid_: Date applied, submission date, created date

**Status**:
Where a **Job Application** currently stands; it can change to any other **Status** at any time.
_Avoid_: Stage, state, phase

**Applied**:
The **Status** of a **Job Application** that has been sent and is waiting for a response, including one the company has gone silent on.

**Interview**:
The **Status** of a **Job Application** whose company is interviewing the **User**, across any number of rounds.

**Offer**:
The **Status** of a **Job Application** whose company has made an offer the **User** has not yet answered.

**Accepted**:
The **Status** of a **Job Application** whose offer the **User** took.

**Rejected**:
The **Status** of a **Job Application** that the company turned down.
_Avoid_: Declined (ambiguous about who said no)

**Withdrawn**:
The **Status** of a **Job Application** that the **User** stopped pursuing, including turning down an **Offer**.
_Avoid_: Declined, cancelled

**Note**:
A short piece of free text a **User** attaches to one **Job Application**, optionally flagged as important.
_Avoid_: Comment, memo

**User**:
A person with an account who owns their **Job Applications** and can see no one else's.
_Avoid_: Account, member, customer (in code: names, files, variables, comments). Text the user reads, such as API summaries, error messages and the README, may say "account", as in "Create an account".

### Authentication

**Refresh Token**:
A single-use, time-limited credential a **User**'s client keeps so it can get a new access token without logging in again.
_Avoid_: Session token, renewal token

**Token Family**:
All the **Refresh Tokens** that descend from one login, each replacing the one before it; only the newest can still be used.
_Avoid_: Session, login session, chain

**Rotation**:
Exchanging a **Refresh Token** for the next one in its **Token Family**, which uses up the old one.
_Avoid_: Renewal

**Token Reuse**:
Presenting a **Refresh Token** that has already been used, including losing a race to use it; it is treated as theft and revokes the whole **Token Family**. Presenting an expired one is not **Token Reuse**.
_Avoid_: Replay, double use
