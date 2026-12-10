
package com.expense.dao;

import com.expense.database.DBConnection;
import com.expense.database.JdbcHelper;
import com.expense.interfaces.RowMapper;
import com.expense.interfaces.UserScopedRepository;
import com.expense.model.Expense;
import com.expense.model.Income;
import com.expense.model.Transaction;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class TransactionDAO
        implements UserScopedRepository<Transaction, Integer> {

    private static final RowMapper<Transaction> MAPPER = rs -> {

        int userId = rs.getInt("user_id");
        int categoryId = rs.getInt("category_id");
        BigDecimal amount = rs.getBigDecimal("amount");
        String description = rs.getString("description");
        LocalDate date = rs.getDate("transaction_date").toLocalDate();

        Transaction transaction;

        if ("INCOME".equals(rs.getString("type"))) {
            transaction = new Income(
                    userId, categoryId, amount, description, date
            );
        } else {
            transaction = new Expense(
                    userId, categoryId, amount, description, date
            );
        }

        transaction.setTransactionId(rs.getInt("transaction_id"));

        return transaction;
    };

    @Override
    public void save(Transaction transaction) throws Exception {

        String sql = """
                INSERT INTO transactions
                (user_id, category_id, amount, type,
                 description, transaction_date)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, transaction.getUserId());
            ps.setInt(2, transaction.getCategoryId());
            ps.setBigDecimal(3, transaction.getAmount());
            ps.setString(4, transaction.getType());
            ps.setString(5, transaction.getDescription());
            ps.setDate(6, Date.valueOf(transaction.getTransactionDate()));

            ps.executeUpdate();
        }
    }

    @Override
    public List<Transaction> findByUser(int userId) throws Exception {

        String sql = """
                SELECT * FROM transactions
                WHERE user_id = ?
                ORDER BY transaction_date DESC, transaction_id DESC
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                return JdbcHelper.toList(rs, MAPPER);
            }
        }
    }

    public BigDecimal getTotalByType(int userId, String type)
            throws Exception {

        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID.");
        }

        if (!"INCOME".equals(type) && !"EXPENSE".equals(type)) {
            throw new IllegalArgumentException(
                    "Type must be INCOME or EXPENSE."
            );
        }

        String sql = """
                SELECT COALESCE(SUM(amount), 0)
                FROM transactions
                WHERE user_id = ? AND type = ?
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setString(2, type);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    /**
     * Calculates expenses for a calendar month.
     * A null categoryId includes all expense categories.
     */
    public BigDecimal getExpenseTotal(int userId,
                                      Integer categoryId,
                                      int month,
                                      int year) throws Exception {

        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID.");
        }

        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Invalid month.");
        }

        if (year < 2000 || year > 2100) {
            throw new IllegalArgumentException("Invalid year.");
        }

        if (categoryId != null && categoryId <= 0) {
            throw new IllegalArgumentException("Invalid category ID.");
        }

        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.plusMonths(1);

        String sql = """
                SELECT COALESCE(SUM(amount), 0)
                FROM transactions
                WHERE user_id = ?
                AND type = 'EXPENSE'
                AND transaction_date >= ?
                AND transaction_date < ?
                """
                + (categoryId == null ? "" : "AND category_id = ?");

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(start));
            ps.setDate(3, Date.valueOf(end));

            if (categoryId != null) {
                ps.setInt(4, categoryId);
            }

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    /**
     * Finds a transaction only if it belongs to the specified user.
     */
    public Optional<Transaction> findById(Integer id, int userId)
            throws Exception {

        if (id == null || id <= 0 || userId <= 0) {
            return Optional.empty();
        }

        String sql = """
                SELECT * FROM transactions
                WHERE transaction_id = ? AND user_id = ?
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.setInt(2, userId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(MAPPER.map(rs))
                        : Optional.empty();
            }
        }
    }

    /**
     * Repository-interface method.
     * Prefer findById(id, userId) in user-facing application code.
     */
    @Override
    public Optional<Transaction> findById(Integer id) throws Exception {

        if (id == null || id <= 0) {
            return Optional.empty();
        }

        String sql = """
                SELECT * FROM transactions
                WHERE transaction_id = ?
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(MAPPER.map(rs))
                        : Optional.empty();
            }
        }
    }

    @Override
    public List<Transaction> findAll() throws Exception {

        String sql = """
                SELECT * FROM transactions
                ORDER BY transaction_date DESC
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            return JdbcHelper.toList(rs, MAPPER);
        }
    }

    @Override
    public void update(Transaction transaction) throws Exception {

        String sql = """
                UPDATE transactions
                SET category_id = ?,
                    amount = ?,
                    type = ?,
                    description = ?,
                    transaction_date = ?
                WHERE transaction_id = ?
                AND user_id = ?
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, transaction.getCategoryId());
            ps.setBigDecimal(2, transaction.getAmount());
            ps.setString(3, transaction.getType());
            ps.setString(4, transaction.getDescription());
            ps.setDate(5, Date.valueOf(transaction.getTransactionDate()));
            ps.setInt(6, transaction.getTransactionId());
            ps.setInt(7, transaction.getUserId());

            ps.executeUpdate();
        }
    }

    @Override
    public void delete(Integer id, int userId) throws Exception {

        if (id == null || id <= 0 || userId <= 0) {
            return;
        }

        String sql = """
                DELETE FROM transactions
                WHERE transaction_id = ? AND user_id = ?
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.setInt(2, userId);

            ps.executeUpdate();
        }
    }

    /**
     * Repository-interface method.
     * Prefer delete(id, userId) in user-facing application code.
     */
    @Override
    public void delete(Integer id) throws Exception {

        if (id == null || id <= 0) {
            return;
        }

        String sql = """
                DELETE FROM transactions
                WHERE transaction_id = ?
                """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);

            ps.executeUpdate();
        }
    }
}
