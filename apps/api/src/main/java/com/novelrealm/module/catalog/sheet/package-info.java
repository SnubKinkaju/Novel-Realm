/**
 * The sheets members report: the app reads a novel on a source and tells the server what it found, which creates the
 * work and its edition, or adds chapters to them. {@link com.novelrealm.module.catalog.sheet.SheetStoredEvent} tells
 * the other modules what a report stored.
 */
@NamedInterface("sheet")
@NullMarked
package com.novelrealm.module.catalog.sheet;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
