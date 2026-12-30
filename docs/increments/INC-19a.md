# INC-19a: A capability for a volunteer coordinator

Spec: [`.work/specs/SPEC-INC-19.md`](../../.work/specs/SPEC-INC-19.md). Branch: `inc/19a-volunteers-capability`.

## 1. Goal and vision link

**No assumptions** (SPEC-INC-19): the same installation answers a question from someone whose work has nothing to do with
the demo's online store.

## 2. What was built

- **The Volunteers demo service** under `/demo/volunteers`: a food drive, its four shifts, and three drivers who are free.
- **The `volunteers` capability:** an endpoint, the data sources `drive-places`, `volunteer-shifts`, and `drivers-to-ask`, and
  the gadget types *Places filled*, *Shifts on Saturday*, and *Drivers to ask*, each with a help page. It adds no host code.
- **Landing page:** the coordinator's question is now marked as part of the demo.
- **User guide:** *Explore the demo* has steps for it, with the assistant or from the gadget library.

## 3. Diagrams changed

None: the `demo` module has the same dependencies.

## 4. Decisions

Spec decisions 1 to 4. ADR-0037 says which of the landing page's questions are in the demo.

## 5. Evidence

- `VolunteersCapabilityTest`: the answer is *22 of 24* and *2 drivers needed at 1 pm*; the shifts and drivers have the data
  the landing page shows; the three gadget types are in the library with their data source and help.
- `DemoServicesTest` reads every item of the new service by its href.

## 6. Not done and why

- **Whether a model picks the new data views** was not measured: the tool selection check needs Ollama. Three more data views
  are in the list a model chooses from, so the check should be run again before the next change to the assistant.
- **The guide's pictures** were not taken again, so the gadget library and Capabilities pictures do not show Volunteers.

## 7. Next part's entry criteria

19a merged with every check green. Nothing else is planned in SPEC-INC-19.
