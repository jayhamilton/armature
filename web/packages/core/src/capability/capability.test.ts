import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { ProblemError } from "../problem/problem.js";
import {
  CapabilityClient,
  canConfigure,
  canUnregister,
  commandOutcome,
  commandsOf,
  contributionSummary,
  hasLinkRelation,
  isContributed,
  lifecycleSteps,
  settingsChanges,
  type CapabilityConfiguration,
  type CapabilityResource,
  type GadgetTypeResource,
} from "./capability.js";

interface Sent {
  readonly method: string;
  readonly url: string;
  readonly headers: Record<string, string>;
  readonly body?: string;
}

/** Answers each request from `routes` by method and path, and keeps what was sent. */
function fakeFetch(routes: Record<string, () => Response>, sent: Sent[]): typeof fetch {
  return (async (input: string | URL | Request, init?: RequestInit) => {
    const url = String(input);
    const method = init?.method ?? "GET";
    sent.push({ method, url, headers: (init?.headers ?? {}) as Record<string, string>, ...(init?.body ? { body: String(init.body) } : {}) });
    const route = routes[`${method} ${url}`];
    return route ? route() : new Response(null, { status: 404 });
  }) as typeof fetch;
}

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

const hosting: CapabilityResource = {
  id: "hosting",
  href: "/capability/hosting",
  "@type": "Capability",
  publisher: "armature-demo",
  version: "1.1.0",
  displayName: "Hosting",
  state: "ACTIVE",
  contributes: { gadgets: 1, commands: 1 },
  _links: {
    self: { href: "/capability/hosting" },
    "arm:disable": { href: "/capability/hosting/disable", title: "Turn this capability off" },
    "arm:configuration": { href: "/capability/hosting/configuration" },
  },
};

const siteHealth: GadgetTypeResource = {
  id: "SiteHealthGadget",
  href: "/gadgetType/SiteHealthGadget",
  "@type": "GadgetType",
  componentType: "StatisticComponent",
  type: "SiteHealthGadget",
  capability: "hosting",
  title: "Site health",
  helpTopic: "capabilities/hosting-site-health",
};

const pie: GadgetTypeResource = { id: "PieChartComponent", href: "/gadgetType/PieChartComponent", "@type": "GadgetType", componentType: "PieChartComponent", title: "Pie Chart" };

describe("capability contributions in a host", () => {
  it("reads the commands a gadget offers from its arm:command links, and none without them", () => {
    const data = {
      _links: {
        self: { href: "/gadgetInstance/g1/data" },
        "arm:command": [{ href: "/gadgetInstance/g1/command/hosting.openTicket", name: "hosting.openTicket", title: "Open a support ticket" }],
      },
    };
    assert.deepEqual(commandsOf(data), [{ href: "/gadgetInstance/g1/command/hosting.openTicket", name: "hosting.openTicket", title: "Open a support ticket" }]);
    assert.deepEqual(commandsOf({ _links: { self: { href: "/x" } } }), []);
    assert.deepEqual(commandsOf(undefined), []);
  });

  it("keeps only contributed gadget types for the library", async () => {
    const sent: Sent[] = [];
    const client = new CapabilityClient({ baseUrl: "", fetch: fakeFetch({ "GET /gadgetType": () => json([pie, siteHealth]) }, sent) });
    assert.deepEqual(await client.contributedTypes(), [siteHealth]);
    assert.equal(isContributed(pie), false);
  });

  it("runs a command through its link with the session's CSRF header", async () => {
    const sent: Sent[] = [];
    const client = new CapabilityClient({
      baseUrl: "http://backend",
      headers: (method): Record<string, string> => (method === "POST" ? { "X-XSRF-TOKEN": "t" } : {}),
      fetch: fakeFetch(
        {
          "POST http://backend/gadgetInstance/g1/command/hosting.openTicket": () =>
            json({ "@type": "CommandResult", command: "hosting.openTicket", title: "Open a support ticket", status: 201, resource: { id: "TT-1" } }),
        },
        sent,
      ),
    });
    const result = await client.run({ href: "/gadgetInstance/g1/command/hosting.openTicket", name: "hosting.openTicket", title: "Open a support ticket" });
    assert.equal(result.status, 201);
    assert.equal(sent[0]?.headers["X-XSRF-TOKEN"], "t");
  });

  it("turns a refused command into a problem", async () => {
    const client = new CapabilityClient({
      baseUrl: "",
      fetch: fakeFetch(
        {
          "POST /gadgetInstance/g1/command/hosting.openTicket": () =>
            new Response(JSON.stringify({ type: "https://armature.dev/problems/command-not-offered", title: "Command not offered", status: 409 }), {
              status: 409,
              headers: { "Content-Type": "application/problem+json" },
            }),
        },
        [],
      ),
    });
    const link = { href: "/gadgetInstance/g1/command/hosting.openTicket", name: "hosting.openTicket", title: "Open a support ticket" };
    const error = await client.run(link).then(
      () => undefined,
      (refused: unknown) => refused,
    );
    assert.ok(error instanceof ProblemError);
    assert.equal(commandOutcome(link, { error }), "Open a support ticket did not work: Command not offered");
    assert.equal(
      commandOutcome(link, { result: { "@type": "CommandResult", command: link.name, title: link.title, status: 201, resource: { id: "TT-1" } } }),
      "Open a support ticket: done (TT-1)",
    );
  });

  it("reads a contributed help page as markdown, and nothing when it is gone", async () => {
    const sent: Sent[] = [];
    const client = new CapabilityClient({
      baseUrl: "",
      fetch: fakeFetch({ "GET /help/capabilities/hosting-site-health": () => new Response("# Site health\n", { status: 200 }) }, sent),
    });
    assert.equal(await client.help("capabilities/hosting-site-health"), "# Site health\n");
    assert.equal(sent[0]?.headers["Accept"], "text/markdown");
    assert.equal(await client.help("capabilities/billing-charges"), undefined);
  });

  it("offers only the lifecycle steps the capability's links allow", () => {
    assert.deepEqual(lifecycleSteps(hosting), [{ relation: "arm:disable", label: "Disable", title: "Turn this capability off" }]);
    assert.equal(canUnregister(hosting), false);
    assert.equal(canConfigure(hosting), true);
  });

  it("follows a lifecycle link and changes settings with a merge patch", async () => {
    const sent: Sent[] = [];
    const client = new CapabilityClient({
      baseUrl: "",
      fetch: fakeFetch(
        {
          "POST /capability/hosting/disable": () => json({ ...hosting, state: "DISABLED", _links: { "arm:enable": { href: "/capability/hosting/enable" } } }),
          "PATCH /capability/hosting/configuration": () =>
            json({
              "@type": "CapabilityConfiguration",
              capability: { id: "hosting", href: "/capability/hosting" },
              title: "Hosting",
              properties: [{ key: "hosting.ticketSeverity", value: "critical" }],
              values: { "hosting.ticketSeverity": "critical" },
            }),
        },
        sent,
      ),
    });
    const disabled = await client.follow(hosting, "arm:disable");
    assert.equal(disabled.state, "DISABLED");
    assert.deepEqual(lifecycleSteps(disabled).map((step) => step.relation), ["arm:enable"]);
    await assert.rejects(client.follow(disabled, "arm:disable"), /offers no arm:disable/);
    assert.deepEqual((await client.configure(hosting, { "hosting.ticketSeverity": "critical" })).values, { "hosting.ticketSeverity": "critical" });
    assert.equal(sent[1]?.headers["Content-Type"], "application/merge-patch+json");
  });

  it("sums up what a capability adds in a few words", () => {
    assert.equal(contributionSummary(hosting), "1 gadget type, 1 command");
    assert.equal(contributionSummary({ ...hosting, contributes: { help: 2, endpoints: 1, menus: 1 } }), "1 endpoint, 2 help pages");
    assert.equal(contributionSummary({ ...hosting, contributes: { skills: 1 } }), "1 assistant skill");
    assert.equal(contributionSummary({ ...hosting, contributes: {} }), "nothing yet");
  });

  it("sends only the settings the form changed, each as its type", () => {
    const configuration: CapabilityConfiguration = {
      "@type": "CapabilityConfiguration",
      capability: { id: "hosting", href: "/capability/hosting" },
      title: "Hosting",
      properties: [
        { key: "hosting.ticketSeverity", value: "major", controlType: "dropdown" },
        { key: "hosting.retries", value: 3, controlType: "number", schema: { type: "number" } },
        { key: "hosting.heading", controlType: "section" },
      ],
      values: { "hosting.ticketSeverity": "major", "hosting.retries": 3 },
    };
    assert.deepEqual(settingsChanges(configuration, { "hosting.ticketSeverity": "major", "hosting.retries": "3" }), {});
    assert.deepEqual(settingsChanges(configuration, { "hosting.ticketSeverity": "critical", "hosting.retries": "5", "hosting.heading": "" }), {
      "hosting.ticketSeverity": "critical",
      "hosting.retries": 5,
    });
  });
});

describe("hasLinkRelation", () => {
  it("finds a relation among the links of a Link header, quoted or not", () => {
    assert.equal(hasLinkRelation('</capability>; rel="arm:register"; title="Register a capability"', "arm:register"), true);
    assert.equal(hasLinkRelation("</a>; rel=next, </capability>; rel=arm:register", "arm:register"), true);
    assert.equal(hasLinkRelation('</capability>; rel="self arm:register"', "arm:register"), true);
    assert.equal(hasLinkRelation('</capability>; rel="arm:registered"', "arm:register"), false);
    assert.equal(hasLinkRelation(null, "arm:register"), false);
  });
});

describe("CapabilityClient.catalog", () => {
  it("lists the capabilities and says whether the list offers arm:register", async () => {
    const sent: Sent[] = [];
    const offered = new CapabilityClient({
      baseUrl: "",
      fetch: fakeFetch({ "GET /capability": () => new Response("[]", { status: 200, headers: { Link: '</capability>; rel="arm:register"' } }) }, sent),
    });
    assert.deepEqual(await offered.catalog(), { capabilities: [], canRegister: true });
    const notOffered = new CapabilityClient({
      baseUrl: "",
      fetch: fakeFetch({ "GET /capability": () => new Response("[]", { status: 200 }) }, sent),
    });
    assert.deepEqual(await notOffered.catalog(), { capabilities: [], canRegister: false });
  });
});
