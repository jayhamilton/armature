---
title: "arm:configuration"
description: "Read and change a capability's settings."
---

# arm:configuration

Read and change the settings a capability declares, such as the Hosting capability's support ticket severity.

| | |
| --- | --- |
| Method | `GET` to read; `PATCH` with a JSON merge patch to change |
| Address | `/capability/{id}/configuration` (the link's `href`) |
| Request | For `PATCH`, values by key: `{ "hosting.ticketSeverity": "critical" }`; `null` returns a setting to its default. Each value must fit its setting. |
| Answer | The settings in the dynamic form's property shape, each with its value now, and `values` by key. |
| Offered when | The capability declares settings, and you hold `capability:manage`. |
