package com.novelrealm.module.library.batch;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record LibraryBatchRequest(@NotEmpty @Size(max=100) List<@NotNull @Valid SelectedEntryRequest> entries,
                                  @NotNull List<Long> presentCategoryIds, @NotNull List<Long> absentCategoryIds) {
    public record SelectedEntryRequest(@Positive long novelId, @NotBlank String membershipVersion) {}
    public record RemovalRequest(@NotEmpty @Size(max=100) List<@NotNull @Valid SelectedEntryRequest> entries) {}
}
