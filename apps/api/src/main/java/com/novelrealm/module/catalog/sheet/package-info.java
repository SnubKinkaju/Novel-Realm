/**
 * The sheets members report: the app reads a novel on a source and tells the server what it found, which creates the
 * work and its edition, or adds to them. Other modules listen to the chapters a report adds.
 */
@NamedInterface("sheet")
@NullMarked
package com.novelrealm.module.catalog.sheet;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
