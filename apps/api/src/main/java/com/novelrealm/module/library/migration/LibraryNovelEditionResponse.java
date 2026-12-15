package com.novelrealm.module.library.migration;

import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.novel.NovelResponse;

/** A novel of the library and the edition the member follows it through, whose source Mihon's migration groups by. */
record LibraryNovelEditionResponse(NovelResponse novel, EditionResponse edition) {}
