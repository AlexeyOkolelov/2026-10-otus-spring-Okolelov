package ru.otus.hw.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.util.CollectionUtils;
import ru.otus.hw.exceptions.EntityNotFoundException;
import ru.otus.hw.models.Author;
import ru.otus.hw.models.Book;
import ru.otus.hw.models.Genre;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


@Repository
@RequiredArgsConstructor
public class JdbcBookRepository implements BookRepository {

    private final GenreRepository genreRepository;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public Optional<Book> findById(long id) {
        String sql = "select b.id, b.title, a.id as author_id, a.full_name, g.id as genre_id, g.name as genre_name "
                + "from books b "
                + "join authors a on a.id = b.author_id "
                + "left join books_genres bg on b.id = bg.book_id "
                + "left join genres g on g.id = bg.genre_id "
                + "where b.id = :id";
        Book book = jdbcTemplate.query(sql, Map.of("id", id), new BookResultSetExtractor());
        return Optional.ofNullable(book);
    }

    @Override
    public List<Book> findAll() {
        var genres = genreRepository.findAll();
        var books = getAllBooksWithoutGenres();
        var relations = getAllGenreRelations();
        mergeBooksInfo(books, genres, relations);
        return books;
    }

    @Override
    public Book save(Book book) {
        if (book.getId() == 0) {
            return insert(book);
        }
        return update(book);
    }

    @Override
    public void deleteById(long id) {
        jdbcTemplate.update("delete from books where id = :id", Map.of("id", id));
    }

    private List<Book> getAllBooksWithoutGenres() {
        return jdbcTemplate.query(
                "select b.id, b.title, a.id as author_id, a.full_name "
                        + "from books b join authors a on b.author_id = a.id",
                new BookRowMapper());
    }

    private List<BookGenreRelation> getAllGenreRelations() {
        return jdbcTemplate.query(
                "select book_id, genre_id from books_genres",
                (rs, rowNum) ->
                        new BookGenreRelation(rs.getLong("book_id"), rs.getLong("genre_id")));
    }

    private void mergeBooksInfo(List<Book> booksWithoutGenres, List<Genre> genres,
                                List<BookGenreRelation> relations) {
        Map<Long, Book> bookMap = getBookMap(booksWithoutGenres);

        Map<Long, Genre> genreMap = getGenreMap(genres);

        for (BookGenreRelation relation : relations) {
            Book book = bookMap.get(relation.bookId);
            Genre genre = genreMap.get(relation.genreId);
            if (book != null && genre != null) {
                book.getGenres().add(genre);
            }
        }
    }

    private Map<Long, Genre> getGenreMap(List<Genre> genres) {
        Map<Long, Genre> genreMap = new HashMap<>();
        for (Genre genre : genres) {
            genreMap.put(genre.getId(), genre);
        }
        return genreMap;
    }

    private Map<Long, Book> getBookMap(List<Book> booksWithoutGenres) {
        Map<Long, Book> bookMap = new HashMap<>();
        for (Book book : booksWithoutGenres) {
            bookMap.put(book.getId(), book);
        }
        return bookMap;
    }

    private Book insert(Book book) {
        var keyHolder = new GeneratedKeyHolder();

        SqlParameterSource sqlParameterSource = new MapSqlParameterSource()
                .addValue("title", book.getTitle())
                .addValue("author_id", book.getAuthor().getId());

        jdbcTemplate.update(
                "insert into books (title, author_id) values (:title, :author_id)",
                sqlParameterSource,
                keyHolder);

        //noinspection DataFlowIssue
        book.setId(keyHolder.getKeyAs(Long.class));
        batchInsertGenresRelationsFor(book);
        return book;
    }

    private Book update(Book book) {
        int updateCount = jdbcTemplate.update(
                "update books set title = :title, author_id = :author_id where id = :id",
                Map.of("title", book.getTitle(), "author_id", book.getAuthor().getId(), "id", book.getId())
        );
        if (updateCount != 0) {
            removeGenresRelationsFor(book);
            batchInsertGenresRelationsFor(book);
        } else {
            throw new EntityNotFoundException(String.format("Book with id %d not found", book.getId()));
        }

        return book;
    }

    private void batchInsertGenresRelationsFor(Book book) {
        List<Genre> genreList = book.getGenres();
        if (!CollectionUtils.isEmpty(genreList)) {
            SqlParameterSource[] batch = book.getGenres().stream()
                    .map(genre -> new MapSqlParameterSource()
                            .addValue("book_id", book.getId())
                            .addValue("genre_id", genre.getId()))
                    .toArray(SqlParameterSource[]::new);

            jdbcTemplate.batchUpdate(
                    "insert into books_genres (book_id, genre_id) values (:book_id, :genre_id)",
                    batch);
        }
    }

    private void removeGenresRelationsFor(Book book) {
        jdbcTemplate.update("delete books_genres where book_id = :book_id", Map.of("book_id", book.getId()));
    }

    private static class BookRowMapper implements RowMapper<Book> {

        @Override
        public Book mapRow(ResultSet rs, int rowNum) throws SQLException {
            long id = rs.getLong("id");
            String title = rs.getString("title");
            Author author = new Author(rs.getLong("author_id"), rs.getString("full_name"));
            return new Book(id, title, author, new ArrayList<>());
        }
    }

    @SuppressWarnings("ClassCanBeRecord")
    @RequiredArgsConstructor
    private static class BookResultSetExtractor implements ResultSetExtractor<Book> {

        @Override
        public Book extractData(ResultSet rs) throws SQLException, DataAccessException {
            if (rs.next()) {
                long id = rs.getLong("id");
                String title = rs.getString("title");
                Author author = new Author(rs.getLong("author_id"), rs.getString("full_name"));
                Book book = new Book(id, title, author, new ArrayList<>());
                do {
                    long genreId = rs.getLong("genre_id");
                    book.getGenres().add(new Genre(genreId, rs.getString("genre_name")));
                } while (rs.next());
                return book;
            }
            return null;
        }
    }

    private record BookGenreRelation(long bookId, long genreId) {
    }
}
