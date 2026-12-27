---
title: Define an endpoint
description: Connect a service, so people can make datasets of what it answers.
topic: task
---

# Define an endpoint

An endpoint is a service's address and the key it needs. People then [make datasets](make-a-dataset.md) of what it answers,
and gadgets show those. Defining an endpoint needs the Capability Admin role. Others see the list, without the form.

## Steps

1. Select **Settings** at the top of the screen and open the **Endpoints** tab.
2. Under **Define a new endpoint**, enter:
   - **Name** and **Description**, as people will see them when making a dataset;
   - **Address**, the HTTP address that answers JSON. A dataset can add a path to it, so the service's common address,
     such as `https://api.example.com/v2`, serves for all of them;
   - **Authentication**: **None**, **API key header** (a header name and the key), or **Basic auth** (a username and
     password).
3. Select **Test**. Armature reads the address and shows the start of the answer, how long it took, and which gadgets can
   draw it as it is. If it could not be read, you see why.
4. Select **Add**.

To change one, select **Edit**, change the fields, and select **Update**. Leave a secret blank to keep the one saved;
**Test** uses it too.
To remove one, select **Delete** and confirm.

## Good to know

- The address must be on a host your installation allows Armature to reach. Whoever runs Armature lists the hosts in
  `ARMATURE_DATASOURCE_ALLOWED_HOSTS`, separated by commas, and restarts it.
- Endpoints are kept in the server's memory for now, so they are lost when it restarts.
- Every organization on the server can use every endpoint for now. Do not save a key that matters.
- Whoever may make boards can read any address under the endpoint's, with its key. Use a key that can only read, and
  only what everyone may see.

## Related topics

- [Make a dataset](make-a-dataset.md)
- [Connect a gadget to data](connect-a-gadget-to-data.md)
- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
