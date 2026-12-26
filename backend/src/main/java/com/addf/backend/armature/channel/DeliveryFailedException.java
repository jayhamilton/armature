package com.addf.backend.armature.channel;

/** A channel could not deliver; the router passes the notice to the next channel (SPEC-INC-09, 09c). */
public class DeliveryFailedException extends RuntimeException {

    public DeliveryFailedException(String why) {
        super(why);
    }
}
