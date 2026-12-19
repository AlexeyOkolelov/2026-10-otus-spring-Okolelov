package ru.otus.hw.repositories;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.otus.hw.models.Genre;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Репозиторий на основе Jdbc для работы с жанрами")
@JdbcTest
@Import(JdbcGenreRepository.class)
class JdbcGenreRepositoryTest {

    public static final String GENRE_1 = "Genre_1";

    public static final String GENRE_2 = "Genre_2";

    public static final String GENRE_3 = "Genre_3";

    public static final String GENRE_4 = "Genre_4";

    public static final String GENRE_5 = "Genre_5";

    public static final String GENRE_6 = "Genre_6";

    @Autowired
    private JdbcGenreRepository genreRepository;

    @DisplayName("должен загружать список всех жанров")
    @Test
    void shouldReturnCorrectGenresList() {
        var actual = genreRepository.findAll();
        assertThat(actual).hasSize(6)
                .extracting(Genre::getName)
                .containsExactly(GENRE_1, GENRE_2, GENRE_3, GENRE_4, GENRE_5, GENRE_6);
    }

    @DisplayName("должен загружать жанры по набору id")
    @Test
    void shouldReturnGenresByIds() {
        var actual = genreRepository.findAllByIds(Set.of(1L, 3L, 5L));
        assertThat(actual).hasSize(3)
                .extracting(Genre::getId)
                .containsExactlyInAnyOrder(1L, 3L, 5L);
    }

    @DisplayName("должен возвращать пустой список при пустом наборе id")
    @Test
    void shouldReturnEmptyListForEmptyIds() {
        assertThat(genreRepository.findAllByIds(Set.of())).isEmpty();
    }
}
