package com.scc.model;

public record Transaction(int txnId, int userId, String username, String type,
                          double amount, String status, String createdAt) {
}
