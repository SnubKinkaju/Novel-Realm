package com.novelrealm.module.library.category;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class CategoryRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private CategoryRepository categories;

    @Test
    void keepsTheNovelsOfACategoryInTheJoinTable() {
        long reader = reader("keeper");
        long first = novel("first");
        long second = novel("second");
        CategoryEntity category = new CategoryEntity(reader, "Favorites");
        category.addNovel(first);
        category.addNovel(second);
        Long categoryId = entities.persistAndFlush(category).getId();
        entities.clear();

        CategoryEntity loaded = categories.findByIdAndUserId(categoryId, reader).orElseThrow();
        loaded.removeNovel(first);
        entities.flush();

        assertThat(novelsInJoinTable(categoryId)).containsExactly(second);
    }

    @Test
    void findsACategoryOnlyForTheReaderWhoOwnsIt() {
        long owner = reader("owner");
        long stranger = reader("stranger");
        Long categoryId = entities.persistAndFlush(new CategoryEntity(owner, "Mine")).getId();

        assertThat(categories.findByIdAndUserId(categoryId, stranger)).isEmpty();
        assertThat(categories.findByIdAndUserId(categoryId, owner)).isPresent();
    }

    @Test
    void listsTheCategoriesOfAReaderByName() {
        long reader = reader("sorter");
        entities.persist(new CategoryEntity(reader, "Zebra"));
        entities.persist(new CategoryEntity(reader, "Apple"));
        entities.persist(new CategoryEntity(reader("other"), "Middle"));

        List<CategoryEntity> found = categories.findByUserIdOrderByNameAsc(reader);

        assertThat(found).extracting(CategoryEntity::getName).containsExactly("Apple", "Zebra");
        assertThat(categories.existsByUserIdAndName(reader, "Apple")).isTrue();
    }

    private List<Long> novelsInJoinTable(Long categoryId) {
        return entities.getEntityManager()
                .createNativeQuery("SELECT novel_id FROM category_novel WHERE category_id = :categoryId")
                .setParameter("categoryId", categoryId)
                .getResultStream()
                .map(novelId -> ((Number) novelId).longValue())
                .toList();
    }

    private long reader(String pseudo) {
        return insert("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES (:name, :name || '@example.com', 'LOCAL', now(), now()) RETURNING id
                """, pseudo);
    }

    private long novel(String slug) {
        return insert("""
                WITH novel AS (
                    INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                    VALUES (:name, 'Title ' || :name, 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """, slug);
    }

    private long insert(String statement, String name) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery(statement)
                .setParameter("name", name)
                .getSingleResult()).longValue();
    }
}
