# 36. Organizations connect their own services: approved public hosts, and encrypted credentials

## Status

Accepted (SPEC-INC-14, 14c). The owner asked for the step on 2026-12-27.

## Context and Problem Statement

People bring their own data by connecting a service: an address that Armature's server reads, with a key. Until now
whoever ran Armature had to list each host and restart it, and keys were lost with the server's memory. If an organization's
administrator can name any address, the server can be made to read what only its own network should reach. And a key that
survives a restart is a key in a database and its backups. How can this be opened to administrators safely?

## Decision Drivers

- Connecting a service should need nobody but the organization's own administrator.
- The server stands inside its operator's network. A cloud's metadata service is one GET away.
- A copy of the database must not be enough to use anyone's keys.
- No new service to run, and no dependency outside the policy.

## Considered Options

1. Any public address, without approval.
2. Each organization approves hosts, public ones only; private ones stay with the operator.
3. An outgoing proxy that enforces the rules.

For credentials: encryption by the application with a key from the environment, PostgreSQL's `pgcrypto`, or a secret store
such as Vault.

## Decision Outcome

Option 2, and encryption by the application with Java's own AES-256-GCM.

- **Approval is a deliberate, recorded step.** A mistyped address, or one pasted from elsewhere, is not read until someone
  has seen the host's name and approved it. The audit trail keeps who did.
- **Public means every address of the name.** It is looked up again before every request. Redirects are not followed.
- **The key is in `ARMATURE_DATASOURCE_CREDENTIAL_KEY`.** Each credential is bound to its endpoint, so it cannot be moved to
  another row. With `pgcrypto` the key would travel to the database in each query.

### Consequences

- Good: an administrator connects a public service without a restart, and cannot reach the operator's network.
- Good: a stolen backup has no usable keys.
- Bad: whoever has both the database and the environment has the keys. A secret store would be stronger; it can replace
  `CredentialCipher`.
- Bad: losing or changing the key loses the credentials. They are entered again; there is no rotation yet.
- Bad: the name is looked up once for the check and again for the connection. Java remembers an answer for some seconds, so
  both see the same one, except at the moment it expires. Someone who controls a name and can approve it has a very small
  chance there. An operator who needs certainty blocks private addresses for the server in its network too.

## More Information

`ReachableHosts`, `PublicAddresses`, `CredentialCipher`, `docs/security/README.md`, `docs/help/tasks/define-an-endpoint.md`.
