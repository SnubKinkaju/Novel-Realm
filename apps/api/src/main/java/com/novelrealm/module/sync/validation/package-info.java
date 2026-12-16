/**
 * The checks of a batch before it applies: an entry the server cannot take is refused alone, a text longer than its
 * column is cut, a cover off the hosts of its source is dropped, and a stamp too far ahead of the server's clock is
 * lowered to it and reported.
 */
@NullMarked
package com.novelrealm.module.sync.validation;

import org.jspecify.annotations.NullMarked;
