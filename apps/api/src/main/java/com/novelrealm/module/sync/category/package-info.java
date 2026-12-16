/**
 * The categories of a member and the memberships of their novels: each field and each membership the latest change
 * wins, a deletion is final, a category a membership names before it arrives waits as a placeholder, and two live
 * categories of the same name merge into the older one.
 */
@NullMarked
package com.novelrealm.module.sync.category;

import org.jspecify.annotations.NullMarked;
