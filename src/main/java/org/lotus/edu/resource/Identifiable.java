package org.lotus.edu.resource;

/**
 * Represents supplier of unique IDs.
 */
@FunctionalInterface
public interface Identifiable {
    String getId();
}
