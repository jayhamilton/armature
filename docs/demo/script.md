# The demo script: one person, one question

The side by side demo of INC-10 (the plan's "the side by side demo script with one persona and one question").

## The persona

**Alice, operations manager at Acme Corp** (the demo user `alice@example.com`). Acme runs an online store on four
services: website hosting, traffic reports, servers that scale by themselves, and one bill for all of them. Alice is not
technical; she looks after the store and the budget.

## The question

> "Why was my bill higher this month, and is it related to last week's slowdown?"

It needs all four services: Billing shows the extra charge, Traffic shows the sale's visitors, Hosting shows when the site
was slow, and Servers shows which servers scaling added. The scenario is at its *billed* step
(`POST /demo/scenario/billed`): the sale brought 18.4 and 21.7 thousand visitors on Dec 8 and 9, the site was slow from
Dec 8, 09:12 to Dec 9, 16:40, scaling added two servers to keep up, and the December bill carries USD 84.50 for
*Extra servers*.

## In the traditional world: four portals

Each service has its own portal, built by its own team, with its own sign in, its own navigation, and its own look
(`web/hosts/portals`).

1. **Billing Center** (Billing): sign in, open *Statements*, open *Statement 2026-12*, find *Extra servers USD 84.50*.
2. **Traffic Insights**: log in, open *Visitors*, find the spike on Dec 8 and 9.
3. **Hosting Status**: sign in, open *Incidents*, find the slowdown from Dec 8 to Dec 9.
4. **Server Manager** (Servers): continue with her account, open *Servers*, open *Web server 3*, read
   when scaling added it.

Then Alice puts the four together herself: the dates line up, so the extra charge came from the sale.

## In Armature: one question

1. Sign in.
2. Ask the assistant the question.
3. Read the answer, which already puts the four together, and apply the board it proposes: the charges, the
   visitors by day, the site's speed, and the servers, on one board she can pin and come back to.

## What is measured

Clicks, fields typed, screens, distinct UIs learned, an estimate of a person's time, and the code needed to add a
service (a portal against a manifest). How, and the numbers: [the demo guide](README.md).
