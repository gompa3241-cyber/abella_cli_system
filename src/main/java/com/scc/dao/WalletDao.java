package com.scc.dao;

import com.scc.model.Wallet;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class WalletDao {

    private final TransactionDao transactionDao = new TransactionDao();

    /** Creates the user's wallet (balance 0) if it does not exist yet. */
    static void ensureWallet(Connection conn, int userId) throws SQLException {
        String sql = "INSERT OR IGNORE INTO wallets (user_id, balance) VALUES (?, 0)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.executeUpdate();
        }
    }

    public double getBalance(int userId) {
        String sql = "SELECT balance FROM wallets WHERE user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection()) {
            ensureWallet(conn, userId);
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setInt(1, userId);
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        return rs.getDouble("balance");
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Error reading balance: " + e.getMessage());
        }
        return 0;
    }

    /** Returns false when the balance is too low (or on a database error). */
    public boolean withdraw(int userId, double amount) {
        String debitSql = "UPDATE wallets SET balance = balance - ? WHERE user_id = ? AND balance >= ?";
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                ensureWallet(conn, userId);
                try (PreparedStatement debit = conn.prepareStatement(debitSql)) {
                    debit.setDouble(1, amount);
                    debit.setInt(2, userId);
                    debit.setDouble(3, amount);
                    if (debit.executeUpdate() == 0) {
                        conn.rollback();
                        return false;
                    }
                }
                transactionDao.insert(conn, userId, "WITHDRAW", amount, "COMPLETED", null);
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("Error withdrawing coins: " + e.getMessage());
            return false;
        }
    }

    /** Moves coins between two customers atomically. Returns null on success, otherwise an error message. */
    public String transfer(int fromUserId, String toUsername, double amount) {
        String findSql = "SELECT user_id FROM users WHERE username = ? AND roles = 'CUSTOMER' AND status = 'APPROVED'";
        String debitSql = "UPDATE wallets SET balance = balance - ? WHERE user_id = ? AND balance >= ?";
        String creditSql = "UPDATE wallets SET balance = balance + ? WHERE user_id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int toUserId = -1;
                try (PreparedStatement find = conn.prepareStatement(findSql)) {
                    find.setString(1, toUsername);
                    try (ResultSet rs = find.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "Recipient not found (must be an approved CUSTOMER account).";
                        }
                        toUserId = rs.getInt("user_id");
                    }
                }
                if (toUserId == fromUserId) {
                    conn.rollback();
                    return "You cannot transfer coins to yourself.";
                }

                ensureWallet(conn, fromUserId);
                ensureWallet(conn, toUserId);

                try (PreparedStatement debit = conn.prepareStatement(debitSql)) {
                    debit.setDouble(1, amount);
                    debit.setInt(2, fromUserId);
                    debit.setDouble(3, amount);
                    if (debit.executeUpdate() == 0) {
                        conn.rollback();
                        return "Insufficient balance.";
                    }
                }
                try (PreparedStatement credit = conn.prepareStatement(creditSql)) {
                    credit.setDouble(1, amount);
                    credit.setInt(2, toUserId);
                    credit.executeUpdate();
                }

                transactionDao.insert(conn, fromUserId, "TRANSFER_OUT", amount, "COMPLETED", toUserId);
                transactionDao.insert(conn, toUserId, "TRANSFER_IN", amount, "COMPLETED", fromUserId);
                conn.commit();
                return null;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("Error transferring coins: " + e.getMessage());
            return "Database error: " + e.getMessage();
        }
    }

    /** All CUSTOMER accounts with their balance (0 if they never opened a wallet). */
    public List<Wallet> getAllCustomerWallets() {
        List<Wallet> wallets = new ArrayList<>();
        String sql = "SELECT u.user_id, u.username, COALESCE(w.balance, 0) AS balance "
                + "FROM users u LEFT JOIN wallets w ON w.user_id = u.user_id "
                + "WHERE u.roles = 'CUSTOMER' ORDER BY u.username";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                wallets.add(new Wallet(rs.getInt("user_id"), rs.getString("username"), rs.getDouble("balance")));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching customer wallets: " + e.getMessage());
        }
        return wallets;
    }
}
