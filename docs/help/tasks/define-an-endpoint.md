---
title: Define an endpoint
description: Add an HTTP data address that gadgets can choose as their data source.
topic: task
---

# Define an endpoint

Saving an endpoint needs the Capability Admin role. Others see the form, but saving is refused.

## Steps

1. Select **Settings** at the top of the screen and open the **Endpoints** tab.
2. Under **Define a new endpoint**, enter:
   - **Name** and **Description**, as people will see them when choosing a data source;
   - **Address**, the HTTP address that answers JSON;
   - **Tags**, the kinds of gadget that can draw it (a gadget offers the endpoints that share one of its tags);
   - **Authentication**: **None**, **API key header** (a header name and the key), or **Basic auth** (a username and
     password).
3. Select **Add**.

To change one, select **Edit**, change the fields, and select **Update**. Leave a secret blank to keep the one saved.
To remove one, select **Delete** and confirm.

## Good to know

- The address must be one your installation allows Armature to reach.
- Endpoints are kept in the server's memory for now, so they are lost when it restarts.

## Related topics

- [Connect a gadget to data](connect-a-gadget-to-data.md)
- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
