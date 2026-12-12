package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.TransactionDao;
import com.scc.dao.WalletDao;
import com.scc.model.Transaction;
import com.scc.model.Wallet;
import com.scc.model.user;

import java.util.List;
import java.util.Scanner;

public class StaffMenu {

    private final Scanner scanner;
    private final TransactionDao transactionDao = new TransactionDao();
    private final WalletDao walletDao = new WalletDao();
    private final ActivityLogDao logDao = new ActivityLogDao();

    public StaffMenu(Scanner scanner) {
        this.scanner = scanner;
    }

    public void display(user staff) {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("\n=================================");
            System.out.println("          STAFF DASHBOARD        ");
            System.out.println("=================================");
            System.out.println("1. View Pending Deposit Requests");
            System.out.println("2. Approve Deposit Request");
            System.out.println("3. Reject Deposit Request");
            System.out.println("4. View All Transactions");
            System.out.println("5. View Customer Wallets");
            System.out.println("6. Logout");
            System.out.print("Choose an option (1-6): ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> ConsoleUtil.printTransactions(
                        transactionDao.getPendingDeposits(), "PENDING DEPOSIT REQUESTS");
                case "2" -> reviewDeposit(staff, true);
                case "3" -> reviewDeposit(staff, false);
                case "4" -> ConsoleUtil.printTransactions(transactionDao.getAll(), "ALL TRANSACTIONS");
                case "5" -> viewCustomerWallets();
                case "6" -> {
                    logDao.logAction(staff.user_id(), "USER_LOGOUT",
                            "Staff " + staff.username() + " (ID: " + staff.user_id() + ") logged out.");
                    System.out.println("Logging out from Staff Dashboard...");
                    loggedIn = false;
                }
                default -> System.out.println("-> [ERROR] Invalid Option. Please choose between 1 and 6.");
            }
        }
    }

    private void reviewDeposit(user staff, boolean approve) {
        List<Transaction> pending = transactionDao.getPendingDeposits();
        if (pending.isEmpty()) {
            System.out.println("-> No pending deposit requests.");
            return;
        }
        ConsoleUtil.printTransactions(pending, "PENDING DEPOSIT REQUESTS");
        String verb = approve ? "approve" : "reject";
        int txnId = ConsoleUtil.readInt(scanner, "Enter Transaction ID to " + verb + " (or 0 to cancel): ");

        if (txnId == 0) {
            System.out.println("-> Operation cancelled.");
            return;
        }
        boolean exists = pending.stream().anyMatch(t -> t.txnId() == txnId);
        if (!exists) {
            System.out.println("-> Transaction ID not found in pending list.");
            return;
        }

        boolean ok = approve ? transactionDao.approveDeposit(txnId) : transactionDao.rejectDeposit(txnId);
        if (ok) {
            logDao.logAction(staff.user_id(), approve ? "DEPOSIT_APPROVED" : "DEPOSIT_REJECTED",
                    "Staff " + staff.user_id() + " " + verb + "d deposit #" + txnId);
            System.out.println("-> Deposit #" + txnId + (approve ? " approved and credited!" : " rejected."));
        } else {
            System.out.println("-> Failed to " + verb + " deposit.");
        }
    }

    private void viewCustomerWallets() {
        List<Wallet> wallets = walletDao.getAllCustomerWallets();
        System.out.println("\n========================= CUSTOMER WALLETS =========================");
        if (wallets.isEmpty()) {
            System.out.println("-> No Records Found");
            return;
        }
        System.out.printf("%-5s | %-15s | %-12s%n", "ID", "Username", "Balance");
        System.out.println("-".repeat(40));
        for (Wallet w : wallets) {
            System.out.printf("%-5d | %-15s | %-12.2f%n", w.userId(), w.username(), w.balance());
        }
        System.out.println("-".repeat(40));
    }
}
