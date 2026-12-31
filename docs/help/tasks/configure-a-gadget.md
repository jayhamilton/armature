---
title: Configure a gadget
description: Change a gadget's title, display options, data, and card in its configuration panel.
topic: task
---

# Configure a gadget

## Steps

1. Select **Configure** in the gadget's header. The **Configure** panel opens beside the board. While you configure it,
   the gadget has a ring in the app's color, its header is tinted, and a *Configuring* tag follows its title, so
   nothing covers the gadget itself. One gadget is configured at a time: select **Configure** on another gadget and
   the panel shows that gadget's settings instead, while the first gadget leaves configuration mode and keeps what you
   changed.
2. Change the settings on the panel's tabs, usually **Configuration** (title and display options) and **Data**.

   [![The Configure panel for a bar chart, with its data source and Save marked, beside the gadget in configuration mode](../images/configure-a-gadget.png)](../images/configure-a-gadget.png)

3. Select **Save**. The panel says *Saved!* and the gadget redraws.
4. Select **Exit Configuration** in the gadget's header when you are done.

What each setting does is on the gadget type's reference page; select **Help** in the gadget's header to read it
beside the board.

## Make one gadget's background transparent

A gadget can sit straight on the page, with no card behind it, while the gadgets around it keep theirs.
In the Report theme, the default, every gadget already sits on the page, so the setting shows in the other themes;
the pictures here are in Armature dark.

1. Select **Configure** in the gadget's header.
2. On the **Configuration** tab, under **Card** at the end, select **Transparent background**.

   [![The Configure panel with Transparent background marked, beside the board where the Site speed gadget has no card](../images/transparent-gadget-setting.png)](../images/transparent-gadget-setting.png)

3. Select **Save**. The card's fill and shadow go, and the gadget keeps its size, title, and buttons.

The setting is kept with the board, so everyone who opens the board sees the gadget this way, in every theme.
What belongs to the gadget itself stays: a Number Card's tiles, a Table's striped rows, and a Statistic's icon keep
their colors, and a Table's heading row takes the page's color. A gadget drawn by a service's own app shows the page
through it when the app follows Armature's light or dark theme.
Opened full size, the gadget has its card again. Clear **Transparent background** and select **Save** to bring the
card back.

[![A board where the Site speed gadget sits on the page and the other gadgets have their cards](../images/transparent-gadget.png)](../images/transparent-gadget.png)

To take the cards away from every gadget, on every board, as you see them in this browser, use **Transparent card
backgrounds** on the **Application** tab of **Settings**. See [Application tab](../settings/application.md).

## If the buttons are missing

The header shows **Configure** only when you may change the board, the board is not locked or archived, and editing
is not paused on your screen. See [Board states](../concepts/board-states.md).

## Related topics

- [Connect a gadget to data](connect-a-gadget-to-data.md)
- [Move or remove a gadget](move-or-remove-a-gadget.md)
