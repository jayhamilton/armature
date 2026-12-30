/**
 * Demo services (INC-04b): four mock systems an online store runs on (Hosting, Traffic, Servers,
 * Billing) under {@code /demo}, one scenario that moves them together, their endpoints, and a
 * <em>Customer services</em> board for the demo users. A fifth, Volunteers, is about a community food drive instead
 * (SPEC-INC-19). They stand in for a customer's portfolio, so they
 * are open without sign in and reached over HTTP through {@code RestSource}, like any outside system.
 * Switched off with {@code armature.demo.enabled=false}.
 */
@ApplicationModule(displayName = "Demo services", allowedDependencies = { "agent", "board", "capability", "channel", "datasource", "identity", "problem" })
package com.addf.backend.armature.demo;

import org.springframework.modulith.ApplicationModule;
