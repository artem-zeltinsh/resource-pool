package org.lotus.edu.resource;

import java.util.UUID;

/**
 * A resource that can be acquired and released.
 */
public class Resource implements Identifiable {

    private final String id;

    public Resource() {
        this.id = UUID.randomUUID().toString();
    }

    public String getId() {
        return id;
    }
}
