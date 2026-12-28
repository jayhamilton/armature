package com.addf.backend.armature.datasource;

/**
 * Data that a source reads changed: everything under {@code address} may be different now. This is how
 * a pushing source (ADR-0009, {@code updateMode} {@code push}) reports a change, whether the notice comes
 * from a webhook, an MCP {@code resources/updated}, or, for the demo services, from inside the process.
 *
 * @param address an address as endpoints write them: starting with {@code /} for this backend's own
 *        (for example {@code /demo/hosting}), or absolute
 */
public record ExternalDataChanged(String address) {
}
