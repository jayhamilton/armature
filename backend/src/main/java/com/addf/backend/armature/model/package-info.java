/**
 * Model providers and the fallback between them (SPEC-INC-10, 10d; MODEL_INTEGRATION Phase 3). Spring AI configures
 * one chat model from {@code spring.ai.model.chat}; this module puts a {@link
 * com.addf.backend.armature.model.FallbackChatModel} in its place, which tries the providers named by
 * {@code armature.model.chain} in order and counts every time it had to fall back, so falling back never quietly
 * becomes the normal way. Nothing else in Armature knows which provider answered.
 */
@ApplicationModule(displayName = "Model providers", allowedDependencies = { "patterns" })
package com.addf.backend.armature.model;

import org.springframework.modulith.ApplicationModule;
