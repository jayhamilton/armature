---
type: https://jayhamilton.github.io/armature/problems/webhook-signature-invalid
title: The webhook call is not signed by a known sender
status: 401
code: ARM-WEBHOOK-401-SIGNATURE
---

# The webhook call is not signed by a known sender

## What happened

A call reached one of Armature's webhook listeners (`/listener/capability/{id}`), and Armature could not check that it came from the service it claims to come from. The call was refused and nothing was done.

## Why

When Armature subscribes to a capability's events at the service's hub, it gives the hub a secret. Every call the hub makes must carry a Standard Webhooks signature (`webhook-id`, `webhook-timestamp`, and `webhook-signature` headers) made with that secret, with a timestamp no more than five minutes from now. A call without the headers, signed with another secret, signed for another body, or sent too late or too early is refused, so nobody else can make Armature believe that a service's data changed.

## What you can do

- If you run the service, sign each call with the secret from Armature's subscription request (the `secret` member sent to your hub), over `webhook-id.webhook-timestamp.body`, as the Standard Webhooks specification describes.
- If Armature restarted, it subscribed again with a new secret: use the newest subscription and drop the old one.
- Check that the clocks of the service and Armature agree to within a few minutes.
- If the capability is disabled, Armature unsubscribed; enable it and Armature subscribes again.

## For the assistant

Say that a service's event was refused because its signature could not be checked, and that nothing changed in Armature. This is for whoever runs the service, not for the person asking.
