/**
 * The locators of the books the community names: every response that points at a work or a chapter carries one, so
 * that the app finds the novel among its own rows by its source and its address, whatever server id it holds.
 */
@NamedInterface("locator")
@NullMarked
package com.novelrealm.module.catalog.locator;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
