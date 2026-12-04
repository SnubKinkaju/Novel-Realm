package com.novelrealm.module.passage.annotation;

/** The passage annotation does not exist, or does not belong to the reader. Answers 404. */
public class PassageAnnotationNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PassageAnnotationNotFoundException(Long id) {
        super("Annotation introuvable : " + id);
    }
}
