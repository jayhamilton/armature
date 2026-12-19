# Adapter

Armature's domain never names a storage engine, a messaging platform, or a protocol SDK; it owns
small ports, and each technology is an adapter behind one. That is how one board model serves an
in memory demo today, PostgreSQL tomorrow, and capability services later, without the domain
changing (plan, "Core abstractions and SOLID").

## Intent

Convert the interface of a technology into the interface the domain expects, so the domain works
with any implementation of its own port.

## The problem in Armature

`BoardService` needs to load and save whole boards. Writing that against a particular database
API would tie every board rule to it and make the zero setup demo impossible. Instead the domain
declares `BoardRepository`, and each storage technology adapts to it.

## Participants

| Role | Class | Responsibility |
| --- | --- | --- |
| Target (port) | [`BoardRepository`](../../backend/src/main/java/com/addf/backend/armature/board/BoardRepository.java) | Whole boards in, whole boards out |
| Adapter | [`InMemoryBoardRepository`](../../backend/src/main/java/com/addf/backend/armature/board/internal/InMemoryBoardRepository.java) | Boards in a map; the demo default |
| Adapter | [`JdbcBoardRepository`](../../backend/src/main/java/com/addf/backend/armature/board/internal/jdbc/JdbcBoardRepository.java) | Boards in PostgreSQL through Spring Data JDBC, on the `postgres` profile (INC-01b) |
| Adapter (inside it) | [`JsonbConverters`](../../backend/src/main/java/com/addf/backend/armature/board/internal/jdbc/JsonbConverters.java) | Gadget property values to and from a JSONB column |
| Client | [`BoardService`](../../backend/src/main/java/com/addf/backend/armature/board/BoardService.java) | Depends only on the port |

Later adapters follow the same shape: channels (Email, Teams, Slack) behind `OutboundChannel` in
INC-09, and MCP or A2A capability sources behind `CapabilitySource` from INC-06.

## Class diagram

![Adapter class diagram](adapter.svg)

Source: [`adapter.puml`](adapter.puml).

## SOLID callout

**Liskov substitution.** Every adapter passes one contract suite,
[`BoardRepositoryContract`](../../backend/src/test/java/com/addf/backend/armature/board/BoardRepositoryContract.java),
so `BoardService` cannot tell them apart. **Dependency inversion:** the port lives in the domain
module, the adapter in its `internal` package depends on the port, and jMolecules
(`@SecondaryPort`, `@SecondaryAdapter`) plus `ModularityTest` check the direction.

## Tests that prove it

[`InMemoryBoardRepositoryTest`](../../backend/src/test/java/com/addf/backend/armature/board/InMemoryBoardRepositoryTest.java)
runs the contract against the in memory adapter, and
[`JdbcBoardRepositoryTest`](../../backend/src/test/java/com/addf/backend/armature/board/internal/jdbc/JdbcBoardRepositoryTest.java)
runs the same suite against PostgreSQL in a container (skipped where no Docker is available).

## Two adapters, two mappings

The PostgreSQL adapter shows the pattern at two sizes. `JdbcBoardRepository` adapts the whole
port: it maps the domain's immutable `Board` to a `BoardRecord` (the storage shape Spring Data
JDBC understands) and back, so the domain carries no persistence annotation. Inside it,
`JsonbConverters` adapts one value: Spring Data JDBC expects a column value, the domain has a map
of property values, and two small converters translate in each direction.

## The same pattern for identity (INC-01c)

[`ActorResolver`](../../backend/src/main/java/com/addf/backend/armature/identity/ActorResolver.java)
is the port with the plainest job: turn whatever principal a provider sends into an Armature
`Actor`. `LocalActorResolver` answers for Armature's own issuer by reading the user from the
identity store; the Entra adapter the plan schedules will map `oid`, `tid`, and `roles` claims
instead. Both must pass
[`ActorResolverContract`](../../backend/src/test/java/com/addf/backend/armature/identity/ActorResolverContract.java).
Controllers only ever declare an `Actor` parameter, so neither they nor `BoardService` change when
the provider does. Users and organizations sit behind a second port, `IdentityStore`, with the
same two adapters as boards (in memory and PostgreSQL) and one `IdentityStoreContract`.

## Exercise

Write a `FileBoardRepository` that keeps each board as a JSON file. Extend
`BoardRepositoryContract` in its test before writing the adapter, and notice that `BoardService`
and the controllers do not change.
