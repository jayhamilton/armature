## Endpoints tab

An endpoint is a service's address and the key it needs. People make datasets of what it answers, and gadgets show
those. Defining an endpoint is for an Org Admin or a Capability Admin; everyone else sees the list without the form.

### Define a new endpoint

- **Name** and **Description**: what people see when they make a dataset.
- **Address**: the HTTP address that answers JSON, such as `https://api.example.com/v2`. A dataset can add a path to it.
- **Authentication**: **None**, **API key header** (a header name and the key), or **Basic auth** (a username and
  password).
- **Test** reads the address and shows the start of the answer, how long it took, and which gadgets can draw it.
- **Add** saves the endpoint. **Edit** and **Update** change one; leave a secret blank to keep the saved one.

### Approved hosts

Armature reads only hosts your organization approved. If it says it may not read a host yet, select **Approve** and
the host's name, for a service your organization trusts. **Approved hosts** lists them and lets you take an approval
back.

### Good to know

- Use a key that can only read, and only what everyone may see: whoever may make boards can read through the endpoint.
- A service inside your network is approved by whoever runs Armature, not on this tab.

### Related topics

- [Define an endpoint](../tasks/define-an-endpoint.md)
- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
