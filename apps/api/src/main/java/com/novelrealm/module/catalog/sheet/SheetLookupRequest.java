package com.novelrealm.module.catalog.sheet;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The novels of a page of results of sources, to say which of them are known here. */
public record SheetLookupRequest(@NotNull @Size(max = 50) List<@NotNull @Valid SheetAddressRequest> entries) {

    /**
     * A novel at a source.
     *
     * @param source  the key of the source, such as {@code chikari}
     * @param address the address of the novel at the source, as a report stores it
     */
    public record SheetAddressRequest(
            @NotBlank @Size(max = 32) String source, @NotBlank @Size(max = 512) String address) {}
}
