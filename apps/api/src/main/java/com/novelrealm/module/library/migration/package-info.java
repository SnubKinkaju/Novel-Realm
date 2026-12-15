/**
 * The migration of a library entry from one edition to another, as Mihon's: the editions the entries of a member's
 * library follow, what the member read in one, and the move of an entry with its reading to another edition, of the
 * same work or of another. The event of a move is what the reading module carries the chapters read on.
 */
@NamedInterface("migration")
@NullMarked
package com.novelrealm.module.library.migration;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
