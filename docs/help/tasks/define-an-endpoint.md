---
title: Define an endpoint
description: Connect a service, so people can make datasets of what it answers.
topic: task
---

# Define an endpoint

An endpoint is a service's address and the key it needs. People then [make datasets](make-a-dataset.md) of what it answers,
and gadgets show those. Defining an endpoint is for your organization's administrator (the Org Admin or
the Capability Admin role). Others see the list, without the form.

## Steps

1. Select **Settings** at the top of the screen and open the **Endpoints** tab.
2. Under **Define a new endpoint**, enter:
   - **Name** and **Description**, as people will see them when making a dataset;
   - **Address**, the HTTP address that answers JSON. A dataset can add a path to it, so the service's common address,
     such as `https://api.example.com/v2`, serves for all of them;
   - **Authentication**: **None**, **API key header** (a header name and the key), or **Basic auth** (a username and
     password).
3. If Armature says that it may not read the address's host yet, select **Approve** and the host's name. Approve only a
   service your organization trusts. Each host is approved once.
4. Select **Test**. Armature reads the address and shows the start of the answer, how long it took, and which gadgets can
   draw it as it is. If it could not be read, you see why.

   [![The Endpoints tab after a test: the start of the service's answer and the gadgets that can draw it, with Test marked](../images/define-an-endpoint.png)](../images/define-an-endpoint.png)

5. Select **Add**.

To change one, select **Edit**, change the fields, and select **Update**. Leave a secret blank to keep the one saved;
**Test** uses it too. If you move the endpoint to another service, enter the secret again: the saved one is not sent there.
To remove one, select **Delete** and confirm.

## Good to know

- **Approved hosts** lists where your organization's endpoints may be, and lets you take an approval back. Endpoints on
  that host then stay, but are not read.
- Only a host on the public internet can be approved on screen. For a service inside your network, whoever runs Armature
  lists its host in `ARMATURE_DATASOURCE_ALLOWED_HOSTS`, separated by commas, and restarts it.
- An endpoint belongs to your organization. Others neither see it nor read through it. An endpoint that came with a
  capability is for every organization, and changes only with its capability.
- Where Armature keeps its data in a database, endpoints survive a restart, and their secrets are encrypted. Without one,
  as in the demo, they are lost when it restarts.
- Whoever may make boards can read any address under the endpoint's, with its key. Use a key that can only read, and
  only what everyone may see.

## Related topics

- [Make a dataset](make-a-dataset.md)
- [Connect a gadget to data](connect-a-gadget-to-data.md)
- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
