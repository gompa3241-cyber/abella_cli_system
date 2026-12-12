package com.scc.dao;

import com.scc.model.Transaction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class TransactionDao {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String SELECT_BASE =
            "SELECT t.txn_id, t.user_id, u.username, t.type, t.amount, t.status, t.created_at "
                    + "FROM transactions t JOIN users u ON u.user_id = t.user_id ";

    /** Inserts one transaction row using an already-open connection (so callers can wrap it in a DB transaction). */
    public void insert(Connection conn, int userId, String type, double amount,
                       String status, Integer relatedUserId) throws SQLException {
        String sql = "INSERT INTO transactions (user_id, type, amount, status, related_user_id, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.setString(2, type);
            pstmt.setDouble(3, amount);
            pstmt.setString(4, status);
            if (relatedUserId == null) {
                pstmt.setNull(5, Types.INTEGER);
            } else {
                pstmt.setInt(5, relatedUserId);
            }
            pstmt.setString(6, LocalDateTime.now().format(FORMATTER));
            pstmt.executeUpdate();
        }
    }

    /** Customer asks for coins; stays PENDING until a staff member approves or rejects it. */
    public boolean requestDeposit(int userId, double amount) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            insert(conn, userId, "DEPOSIT", amount, "PENDING", null);
            return true;
        } catch (SQLException e) {
            System.err.println("Error creating deposit request: " + e.getMessage());
            return false;
        }
    }

    public List<Transaction> getPendingDeposits() {
        return query(SELECT_BASE + "WHERE t.type = 'DEPOSIT' AND t.status = 'PENDING' ORDER BY t.txn_id ASC", null);
    }

    public List<Transaction> getByUserId(int userId) {
        return query(SELECT_BASE + "WHERE t.user_id = ? ORDER BY t.txn_id DESC", userId);
    }

    public List<Transaction> getAll() {
        return query(SELECT_BASE + "ORDER BY t.txn_id DESC", null);
    }

    /** Marks a PENDING deposit APPROVED and credits the customer's wallet in one atomic DB transaction. */
    public boolean approveDeposit(int txnId) {
        String selectSql = "SELECT user_id, amount FROM transactions "
                + "WHERE txn_id = ? AND type = 'DEPOSIT' AND status = 'PENDING'";
        String markSql = "UPDATE transactions SET status = 'APPROVED' WHERE txn_id = ?";
        String creditSql = "UPDATE wallets SET balance = balance + ? WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int userId = -1;
                double amount = 0;
                try (PreparedStatement sel = conn.prepareStatement(selectSql)) {
                    sel.setInt(1, txnId);
                    try (ResultSet rs = sel.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        userId = rs.getInt("user_id");
                        amount = rs.getDouble("amount");
                    }
                }

                WalletDao.ensureWallet(conn, userId);

                try (PreparedStatement mark = conn.prepareStatement(markSql);
                     PreparedStatement credit = conn.prepareStatement(creditSql)) {
                    mark.setInt(1, txnId);
                    mark.executeUpdate();
                    credit.setDouble(1, amount);
                    credit.setInt(2, userId);
                    credit.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("Error approving deposit: " + e.getMessage());
            return false;
        }
    }

    public boolean rejectDeposit(int txnId) {
        String sql = "UPDATE transactions SET status = 'REJECTED' "
                + "WHERE txn_id = ? AND type = 'DEPOSIT' AND status = 'PENDING'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, txnId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error rejecting deposit: " + e.getMessage());
            return false;
        }
    }

    private List<Transaction> query(String sql, Integer userIdParam) {
        List<Transaction> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            if (userIdParam != null) {
                pstmt.setInt(1, userIdParam);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new Transaction(
                            rs.getInt("txn_id"),
                            rs.getInt("user_id"),
                            rs.getString("username"),
                            rs.getString("type"),
                            rs.getDouble("amount"),
                            rs.getString("status"),
                            rs.getString("created_at")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching transactions: " + e.getMessage());
        }
        return list;
    }
}
