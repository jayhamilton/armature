## Datasets tab

A dataset is a question you ask a service once and save under a name, such as *Open tickets by status*. Anyone in your
organization can then pick it for a gadget, and the assistant can answer from it. You must be signed in, and an
endpoint for the service must exist.

### Make a dataset

1. Choose the **Endpoint**, and add a **Path** if the service has several addresses.
2. Select **Read**. Armature asks the service now.
3. If the answer has more than one list, choose the **List**.
4. Under **What to show**, choose what to take: rows for a table, a name and a number from each row, a count or a total
   for each value of a field, one number, or the answer as it comes.
5. Check the preview, which the gadget itself draws.
6. Enter a **Name** and, if the name does not say enough, a **Description**. The assistant reads both.
7. Change **Read again every (seconds)** if you like, then select **Save dataset**.

### The list of datasets

**Edit** changes one, and every gadget that shows it follows. **Delete** removes it after you confirm. You can change
the datasets you made; an Org Admin can change everyone's.

### Good to know

- Counts and totals cover only what the service answers. A service that sends its list in pages is counted one page
  at a time.
- Everyone in your organization can use a dataset, so read only what they may all see.

### Related topics

- [Make a dataset](../tasks/make-a-dataset.md)
- [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md)
- [Define an endpoint](../tasks/define-an-endpoint.md)
