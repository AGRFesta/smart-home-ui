# Issue Format

How an issue is written: its sections, the Example Mapping inside it, and the test list the TDD loop
works from. The TDD cycle itself is owned by [`TDD.md`](TDD.md).

The format is the one of the backend repository (`smart-home-api`, `docs/ISSUE_FORMAT.md`), adapted
to a client: the sections *Backend contract* and *UI* replace its *Contract*.

---

## Lifecycle

An issue goes through two separate flows, usually in separate sessions:

| | Refinement | Development |
|---|---|---|
| Starts from | An idea or a rough story | An issue with status `ready` |
| Work | Example Mapping: rules, examples, questions | Test list, then the TDD loop of [`TDD.md`](TDD.md) |
| Ends with | An issue with status `ready`, with as few open questions as possible | Code, tests, changelog, and the final GitHub text |
| Human gate | The user declares the issue ready | The user approves the test list |

**The draft is the only hand-over between the two flows.** Development reads the issue, not the
conversation that produced it, so whatever development needs is written in the draft.

**Development can send an issue back to refinement.** The TDD loop adds the rules, examples and
questions it discovers to the map. When the [map health](#map-health) signals say the story is no
longer understood or no longer small, the status returns to `mapping`.

- **A draft lives in `issues/`**, in the project root, one file per issue, named
  `ISSUE-<kebab-case-name>.md`. The folder is ignored by git: a draft changes at every TDD cycle, and
  that churn stays local.
- **A GitHub stub is opened once the user agrees on the draft's title.** It carries the title and one
  line, and it gives the issue its number for branches and commits. The draft records the number in
  its header and becomes `ISSUE-<N>-<kebab-case-name>.md`.
- **A draft refers to another issue by its GitHub number (`#36`), never by a file name**, because
  `issues/` does not reach GitHub. Until the other issue has its number, the draft uses its title; every
  draft that names it gets the number when the stub is opened.
- **A draft is written in Italian.** Code identifiers stay in English (`failedHeaters`,
  `HomeUiState`), and so do the section headings and the `Given` / `When` / `Then` keywords.
- **The draft stays as development left it until the review has passed.** The test list and the
  answered questions tell the reviewer what was already decided. The diff never carries the draft, so
  a reviewer session is told its path.
- **At closing, the English translation replaces the draft, in the same file, and is published as the
  GitHub issue text.** The user starts the closing, after the review: that request covers the whole
  step, with no second file and no further approval. The translation uses the vocabulary of the test
  names and the code. The test list, the answered questions and the discovery markers are removed. The
  published text leaves out the title, the GitHub number and the status, which GitHub already shows.

## Nature

Every issue declares its nature in the header:

- **feature**: adds a behaviour. It carries the full Example Mapping.
- **bug**: fixes a behaviour. The rule states the correct behaviour; its first example reproduces the
  bug with the real values.
- **refactoring**: pure structural change, no new behaviour. It follows the
  [refactoring template](#refactoring-template).
- **removal**: takes a behaviour away, and adds none. It follows the refactoring template, with
  `Nature: removal` in the header. It does not assert the absence of what it removes: the tests that
  guard what remains verify it.

## Example Mapping

Example Mapping is a technique for exploring a story before writing code. It sorts what is known into
four kinds of card, each with its colour:

| Card | Colour | Holds |
|---|---|---|
| Story | 🟨 yellow | The one capability the issue delivers |
| Rule | 🟦 blue | A rule the story must obey |
| Example | 🟩 green | A concrete case of one rule, with values |
| Question | 🟥 red | Something nobody can answer yet |

**One issue holds exactly one story.** Behaviour that belongs to another story becomes a new file in
`issues/`, and the current issue lists it under *Out of scope*.

**Questions do not block the issue.** A question blocks only the examples and tests that depend on it,
and it names them. Many open questions mean the story is not ready for the TDD loop.

### Writing an example for a UI

An example is observed from the outside: from the user's side of the screen and from the backend's
side of the network.

| Part | Holds | Does not hold |
|---|---|---|
| `Given` | What the backend returned, what the screen shows, the platform state (permission, saved token) | The content of a `UiState` or a ViewModel field |
| `When` | One event: a user action, a backend response or stream event, a failure, the passing of time | A method call |
| `Then` | What the user sees or can do, and the request that the backend receives | Colours, spacing, composable names |

```
Given the dashboard shows the area "Soggiorno" with humidity 45%
When  the stream sends "Soggiorno" with a failed humidity
Then  the card shows the warning in place of the humidity
 And  the card still shows the temperature
```

When the cases differ only in values, a table replaces the steps:

| `activeAlerts` | The card shows |
|----------------|----------------|
| `[]` | no indicator |
| 1 alert | the alert icon |
| 2 alerts | the alert icon and `2` |
| failure | the unavailable icon |

**Each story that talks to the backend is checked against these cases.** Each one is covered by an
example, left out explicitly, or written as a question:

- the wait: what the user sees, and whether they can repeat the action;
- the failure: no network, `401`, another error status, and what the screen shows afterwards;
- the partial result: a `FieldResult` failure, a `null` value, an empty list;
- the concurrent update: a `/home/stream` event that arrives while an action is in progress;
- the platform: what Android can do to the app, such as a denied permission, a rotation, or the app
  closed in the background and reopened.

**A purely visual choice is not an example.** Layout, icons, colours and spacing go in the *UI*
section, and a screenshot test or the user's eye verifies them.

### Identifiers

Rules, examples and questions are numbered across the whole issue: `R1`, `R2`, …; `E1`, `E2`, …;
`Q1`, `Q2`, …. A number is never reused, and an example moved under another rule keeps its number.
An identifier becomes stable when the issue gets its test list; refinement may renumber before that.

### Map health

| Signal | Reading |
|---|---|
| More than 6 rules | The story is too big: split it |
| More than 3 examples under one rule | Check what varies between them. Different values are coverage. A different reason is a hidden rule: give it its own card |
| Many open questions | The story is not understood well enough to start |
| Several new stories split off | The original slice was too big; the current story can still proceed |

### Splitting a story

A story can be split across issues, for example first showing a value and then editing it, under two
conditions:

- **The earlier issue states only what stays true after the later one.** An example asserting what the
  later issue will change would break with it.
- **The intermediate state is no worse than before the earlier issue.** When it is worse, both issues
  ship in the same release.

## Template

````markdown
# <Imperative title: what changes>

> GitHub: #<N> · Nature: feature | bug | refactoring | removal · Status: mapping | ready | in-progress | review | closing

## Context
<Why this issue exists and what the user sees today. Short prose.>

## Depends on
- #<N>: <what this issue needs from it>
<or: None.>

## 🟨 Story
<One sentence: who obtains what, and why.>

## Rules

### 🟦 R1: <the rule, one declarative sentence>

**🟩 E1: <short title>**
```
Given <what the backend returned and what the screen shows, with values>
When  <one event>
Then  <what the user sees, or the request the backend receives>
```

**🟥 Q2:** <question about this rule> · blocks: <E3, test 7, or nothing> · answer from: <who or what>

### 🟦 R2: <rule>
…

## Story questions
- **🟥 Q1:** <question about the whole story> · blocks: <items, or nothing>

## Backend contract
Backend version: <minimum version, e.g. v1.5.0> · Docs: `docs/api/<resource>.md`

| Endpoint | Used for | Outcomes the app distinguishes |
|----------|----------|--------------------------------|
| `PUT /…` | … | `200` (R1), `401` (R3), any other failure (R2) |
<or: None.>

## UI
<Which screen changes, and where. A text sketch for each state that looks different. The exact
Italian texts shown to the user.>

## Out of scope
- <what this issue deliberately does not do> (→ #<N> when it became a new story)

## Known limits
- <a behaviour the story accepts and does not fix, with its consequence for the user>
<or: None.>

## Test list
| # | Origin | Level | Test | Kind | Status |
|---|--------|-------|------|------|--------|
| 1 | E1 | unit | <behaviour in domain words> | driving | todo |
| 2 | E2 | compose-ui | … | driving | blocked: Q2 |
| 3 | client: `HomeApiClient` | unit | … | driving | todo |
| 4 | story | integration | … | driving | todo |
| 5 | UI | screenshot | … | verification (from 2) | todo |
````

### Sections

- **Header**: the GitHub number, the nature, and the status:

  | Status | Flow | Meaning |
  |---|---|---|
  | `mapping` | Refinement | Example Mapping in progress |
  | `ready` | Refinement → Development | The user declared the map ready; development may start |
  | `in-progress` | Development | Test list approved, TDD loop running |
  | `review` | Development | Development is finished; the review reads the draft |
  | `closing` | Development | The review has passed; translation and publication |
- **Story**: one sentence. Two sentences that each stand alone are two stories.
- **Rules**: each rule is one declarative sentence, followed by its examples and its questions.
- **Backend contract**: the endpoints the issue uses and the outcomes the app tells apart. The backend
  documentation owns the shape of requests and responses: the issue does not copy it.
- **UI**: what the screen looks like. The behaviour behind each state lives in the rules.
- **Out of scope**: what the issue deliberately leaves out, with the number of the issue that took it.
- **Known limits**: a behaviour the story accepts without fixing it, stated by its effect on the user.

### Reading the backend contract

The backend repository is the sibling folder `../smart-home-api`, also public at
<https://github.com/AGRFesta/smart-home-api>. Each release has a tag, so the documentation is read at
the version the issue declares, without changing the branch of that clone:

```bash
git -C ../smart-home-api fetch --tags
git -C ../smart-home-api show v1.5.0:docs/api/API_INDEX.md
git -C ../smart-home-api diff v1.4.6 v1.5.0 -- docs/api
```

### What stays out of an issue

A feature or bug issue states behaviour, never implementation; a refactoring is the exception. The
test for any decision is whether a user of the app would notice the difference:

- **A user would notice**: the decision is a rule with its examples, or an entry of the *UI* section.
  An undecided effect is a question.
- **A user would not notice**: class names, DTO types, state classes, packages. The code records the
  decision, and [`ARCHITECTURE.md`](ARCHITECTURE.md) owns the conventions.

An issue has no Acceptance criteria, Technical notes or Changelog section. Rules and examples carry
the acceptance criteria, the test list carries the tests, and `CLAUDE.md` asks for the changelog entry
on every user-facing change.

### What the map holds

The map holds the behaviour the issue adds or changes, and the current behaviour that no test protects
yet. A rule of the second kind carries `(current behaviour)` after its sentence. Current behaviour
that a test already protects stays out; when the story cannot be understood without it, the Context
states it in one sentence.

A rule belongs to one issue only. Another issue that needs it relies on it through *Depends on*.

### Test list

The test list is the Phase 0 list of [`TDD.md`](TDD.md), kept inside the draft and updated at every
cycle. Development writes it; a draft in refinement has no test list.

| Column | Values |
|---|---|
| Origin | An example (`E1`), a combination (`E1+E5`), the whole story (`story`, for the integration test), an API client (`client: <Name>`, for a request, or for reading an outcome of the *Backend contract*), or `UI` (for a screenshot) |
| Level | `unit`, `compose-ui` or `integration`, as defined in `TDD.md` § Test Levels; `screenshot`, as defined in [`SCREENSHOT_TESTING.md`](SCREENSHOT_TESTING.md) |
| Kind | `driving`: expected to fail first, and its failure justifies the next production change. `verification (from …)`: expected to pass once the listed tests are green |
| Status | `todo`, `done`, or `blocked: Q<n>` |

Each example is tested once per aspect, at the level that owns it. An example that goes from a tap to
a request splits into a `compose-ui` test (the tap triggers the event) and a `unit` test (the event
sends the request and changes the state). A `screenshot` test is always a verification: its baseline
is recorded from the finished UI, so it never fails first.

**Each outcome in the *Backend contract* table has a `unit` test on the API client, starting from the
raw response.** This covers every status and every form of a field: a value, `null`, a `FieldResult`
failure, a missing key. A `compose-ui` test of the same outcome does not replace it: that test starts
from an object already built, so it stays green even when the client cannot read the JSON (in v1.3.0 a
`null` target temperature was tested only in the UI, and blocked the dashboard).

### Refactoring template

A refactoring changes structure only, so every decision in it is technical and belongs in the issue.
Its invariants take the place of the rules: each states what must not change and how it is verified.

````markdown
# <Imperative title: what changes>

> GitHub: #<N> · Nature: refactoring · Status: mapping | ready | in-progress | review | closing

## Context
<Why the structure must change, and how it stands today.>

## Depends on
<…, or: None.>

## Target
- <the structure after the change>

## Invariants

### I1: <what must not change, one declarative sentence>
Verified by: <the tests or screenshots that guard it; or a manual check, and why no test reaches it>

## Steps
Each step ends with a green build.

1. **<step>:** <what changes; the risk and the invariant it threatens>

## Questions
- **🟥 Q1:** <question> · blocks: <step or nothing> · answer from: <who or what>

## Out of scope
## Known limits
````

### Markers during the loop

- **A question answered while the draft is open** stays visible as `**🟥 Q2:** ✔ → R5`, so the origin
  of `R5` can be traced.
- **A card or test added during the TDD loop** carries `(TDD, cycle <n>)`. The markers show what
  changed after the map was approved.
