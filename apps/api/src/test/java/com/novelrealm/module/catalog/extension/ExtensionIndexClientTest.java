package com.novelrealm.module.catalog.extension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import com.novelrealm.module.catalog.extension.ExtensionIndexResponse.IndexedSite;

class ExtensionIndexClientTest {

    private static final String INDEX = "classpath:extensions/index.json";

    private final ExtensionIndexClient client = clientOf(INDEX);

    @Test
    void listsTheSitesOfTheIndexIgnoringItsOtherKeysAndAPathOutOfTheSites() throws IOException {
        ExtensionIndexResponse index = client.readIndex();

        assertThat(index.sites()).extracting(IndexedSite::key)
                .containsExactly("chikari", "romans", "polyglot", "altered");
        assertThat(index.sites().getFirst().path()).isEqualTo("sites/en/chikari.json");
    }

    @Test
    void readsASiteFileRelativeToTheIndexWithTheHostOfItsBaseAddress() throws IOException {
        ExtensionSiteResponse chikari = client.readSite(entry("chikari"));

        assertThat(chikari).isEqualTo(new ExtensionSiteResponse("chikari", "en", Set.of("chikari.moe")));
    }

    @Test
    void addsTheHttpsMirrorsOfASiteToItsHosts() throws IOException {
        ExtensionSiteResponse romans = client.readSite(entry("romans"));

        assertThat(romans.language()).isEqualTo("fr");
        assertThat(romans.hosts()).containsExactlyInAnyOrder("www.romans.example", "romans-miroir.example");
    }

    @Test
    void refusesASiteFileWhoseDigestIsNotTheOneTheIndexGives() throws IOException {
        IndexedSite altered = entry("altered");

        assertThatThrownBy(() -> client.readSite(altered)).isInstanceOf(IOException.class)
                .hasMessageContaining("altered");
    }

    @Test
    void refusesAnIndexWithoutAListOfSites() {
        ExtensionIndexClient unlisted = clientOf("classpath:extensions-unlisted/index.json");

        assertThatThrownBy(unlisted::readIndex).isInstanceOf(IOException.class);
    }

    @Test
    void refusesAnIndexThatDoesNotExist() {
        ExtensionIndexClient missing = clientOf("classpath:extensions-missing/index.json");

        assertThatThrownBy(missing::readIndex).isInstanceOf(IOException.class);
    }

    private IndexedSite entry(String key) throws IOException {
        return client.readIndex().sites().stream().filter(site -> site.key().equals(key)).findFirst().orElseThrow();
    }

    private static ExtensionIndexClient clientOf(String address) {
        return new ExtensionIndexClient(new ExtensionsProperties(address), new DefaultResourceLoader());
    }
}
