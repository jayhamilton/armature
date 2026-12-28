import assert from "node:assert/strict";
import { beforeEach, describe, it } from "node:test";

import { ProblemError } from "../problem/problem.js";
import { FakeBoardServer } from "./fake-board-server.test-support.js";
import { memberLabel, roleName, SharingClient, sharingView, type RoleAssignment, type SharingTarget } from "./sharing.js";

const ALICE = { id: "u-alice", name: "Alice Ng", email: "alice@example.com" };
const BOB = { id: "u-bob", name: "Bob Ruiz", email: "bob@example.com" };
const CARLA = { id: "u-carla", name: "Carla Diaz", email: "carla@example.com" };

/** Sharing a board straight with the server (SPEC-SHARE-01, part a). */
describe("the sharing client", () => {
  let server: FakeBoardServer;
  let client: SharingClient;
  let target: SharingTarget;

  beforeEach(async () => {
    server = new FakeBoardServer();
    server.offersLinks = true;
    server.members.push(ALICE, BOB, CARLA);
    await server.fetch("http://server/board", { method: "POST", body: JSON.stringify({ id: "b-1", title: "Plan", rows: [] }) });
    client = new SharingClient({ baseUrl: "", fetch: server.fetch });
    target = { boardId: "b-1", shareHref: "/roleAssignment", ownerId: ALICE.id };
  });

  it("shares through the board's link, lists the share, and takes it back", async () => {
    const created = await client.share(target, BOB.id, "board-editor");
    assert.equal(created.role.id, "board-editor");
    assert.deepEqual((await client.sharesOf("b-1")).map((share) => share.user.id), [BOB.id]);
    assert.ok(server.requests.includes("POST /roleAssignment"));

    await client.unshare(created);
    assert.deepEqual(await client.sharesOf("b-1"), []);
    assert.ok(server.requests.includes(`DELETE /roleAssignment/${created.id}`));
  });

  it("lists only the board's own shares", async () => {
    await server.fetch("http://server/board", { method: "POST", body: JSON.stringify({ id: "b-2", title: "Other", rows: [] }) });
    await client.share(target, BOB.id, "board-viewer");
    await client.share({ ...target, boardId: "b-2" }, CARLA.id, "board-viewer");
    assert.deepEqual((await client.sharesOf("b-1")).map((share) => share.user.id), [BOB.id]);
  });

  it("reads every page of a long list", async () => {
    for (let index = 0; index < 130; index++) server.members.push({ id: `u-${index}`, name: `Person ${index}`, email: `p${index}@example.com` });
    assert.equal((await client.members()).length, 133);
  });

  it("puts the shares and the members together, offering only who may still be shared with", async () => {
    await client.share(target, CARLA.id, "board-owner");
    const view = await client.view(target);
    assert.deepEqual(
      view.rows.map((row) => [row.name, row.email, row.roleName]),
      [["Carla Diaz", "carla@example.com", "Owner"]]
    );
    assert.deepEqual(view.offered.map((member) => member.id), [BOB.id]);
  });

  it("turns a refusal into a problem with the server's detail", async () => {
    await client.share(target, BOB.id, "board-viewer");
    await assert.rejects(client.share(target, BOB.id, "board-editor"), (error: unknown) => {
      assert.ok(error instanceof ProblemError);
      assert.match(error.problem.type, /already-shared$/);
      assert.match(error.problem.detail ?? "", /Bob Ruiz already holds Viewer/);
      return true;
    });
  });

  it("sends the session's headers on a change", async () => {
    const seen: Record<string, string>[] = [];
    const watching = new SharingClient({
      baseUrl: "",
      headers: (method): Record<string, string> => (method === "GET" ? {} : { "X-XSRF-TOKEN": "t" }),
      fetch: ((input: string, init: RequestInit = {}) => {
        seen.push((init.headers ?? {}) as Record<string, string>);
        return server.fetch(input, init);
      }) as typeof fetch,
    });
    await watching.share(target, BOB.id, "board-viewer");
    assert.equal(seen[0]!["X-XSRF-TOKEN"], "t");
    assert.equal(seen[0]!["Content-Type"], "application/json");
  });
});

describe("the Share dialog's view", () => {
  const share = (user: string, role: string, name?: string): RoleAssignment => ({
    id: `a-${user}`,
    href: `/roleAssignment/a-${user}`,
    user: { id: user, ...(name ? { name } : {}) },
    role: { id: role },
    scope: { id: "b-1" },
  });

  it("names a share from the members when it carries no name, and sorts by name", () => {
    const view = sharingView([ALICE, BOB, CARLA], [share(CARLA.id, "board-viewer"), share(BOB.id, "board-editor")]);
    assert.deepEqual(view.rows.map((row) => [row.name, row.roleName]), [["Bob Ruiz", "Editor"], ["Carla Diaz", "Viewer"]]);
    assert.deepEqual(view.offered, [ALICE]);
  });

  it("leaves the board's owner out of the people offered", () => {
    assert.deepEqual(sharingView([ALICE, BOB], [], ALICE.id).offered, [BOB]);
  });

  it("still lists a share whose holder is not among the members", () => {
    assert.equal(sharingView([], [share("u-gone", "board-viewer")]).rows[0]!.name, "u-gone");
  });

  it("reads roles and members in words", () => {
    assert.equal(roleName("board-owner"), "Owner");
    assert.equal(roleName("org-auditor", "Auditor"), "Auditor");
    assert.equal(memberLabel(BOB), "Bob Ruiz (bob@example.com)");
    assert.equal(memberLabel({ id: "u-x", email: "x@example.com" }), "x@example.com");
  });
});
