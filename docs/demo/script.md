# The demo script: one person, one question

The side by side demo of INC-10 (the plan's "the side by side demo script with one persona and one question").

## The persona

**Alice, operations manager at Acme Corp** (the demo user `alice@example.com`). Acme runs four services from one
provider: fiber at the main office, a 5G failover line, managed routers, and one bill for all of them. Alice is not
technical; she looks after the office and the budget.

## The question

> "Why was my bill higher this month, and is it related to last week's fiber outage?"

It needs all four services: Billing shows the extra charge, 5G shows the data that caused it, Fiber shows when the
outage was, and Device Management shows the routers failing over. The scenario is at its *billed* step
(`POST /demo/scenario/billed`): the outage ran from Dec 8, 09:12 to Dec 9, 16:40, the routers moved to 5G, data jumped to
18.4 GB and 21.7 GB on those days, and the December bill carries a USD 84.50 *5G data overage*.

## In the traditional world: four portals

Each service has its own portal, built by its own team, with its own sign in, its own navigation, and its own look
(`web/hosts/portals`).

1. **MyBill** (Billing): sign in, open *Statements*, open *Statement 2026-12*, find *5G data overage USD 84.50*.
2. **5G Business Hub**: log in, open *Usage*, find the spike on Dec 8 and 9.
3. **FiberNet Customer Center**: sign in, open *Outages*, find the outage from Dec 8 to Dec 9.
4. **DeviceCare** (Device Management): continue with her account, open *Devices*, open *Main office router*, read its
   failover state.

Then Alice puts the four together herself: the dates line up, so the overage came from the failover.

## In Armature: one question

1. Sign in.
2. Ask the assistant the question.
3. Read the answer, which already puts the four together, and apply the board it proposes: the charges, the outages,
   5G data by day, and the routers' failover, on one board she can pin and come back to.

## What is measured

Clicks, fields typed, screens, distinct UIs learned, an estimate of a person's time, and the code needed to add a
service (a portal against a manifest). How, and the numbers: [the demo guide](README.md).
