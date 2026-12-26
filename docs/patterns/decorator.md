# Decorator

Some duties belong to every call of an object, yet to none of its callers: telling the database whose rows a
connection may see, counting how often a model provider fails. This pattern adds the duty around the object, so the
object and its callers stay as they were.

## Intent

Attach a responsibility to an object by wrapping it in another object with the same interface, which does its part
and passes the call on.

## The problem in Armature

Row level security (INC-10b) needs every connection to carry the caller's organization. Twelve repositories take
connections, and each writes its own SQL; teaching each one to set the organization would repeat the rule twelve times
and miss the thirteenth.

## Participants

| Role | In Armature | Responsibility |
| --- | --- | --- |
| Component | `javax.sql.DataSource` | Hands out connections |
| Concrete component | The connection pool Spring Boot configures | Opens and pools connections |
| Decorator | [`TenantDataSource`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/TenantDataSource.java) | Sets `armature.organization` on each connection before handing it on |

A second decorator, [`MeteredModelProvider`](../../backend/src/main/java/com/addf/backend/armature/model/MeteredModelProvider.java)
(INC-10d), wraps each model provider so every request is counted and timed, without the providers or the fallback
chain knowing.

The tenant decorator is put in place by a bean post processor on the `postgres` profile, so nothing that asks for a
`DataSource` knows it is there.

## How to extend

Wrap the same interface again for another duty; decorators stack. Keep each one to one duty.

## See also

[`docs/security/row-level-security.md`](../security/row-level-security.md); [Adapter](adapter.md), which changes an
interface where a decorator keeps it.
