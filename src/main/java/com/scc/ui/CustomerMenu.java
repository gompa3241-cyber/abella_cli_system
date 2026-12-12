package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.TransactionDao;
import com.scc.dao.WalletDao;
import com.scc.model.user;

import java.util.Scanner;

public class CustomerMenu {

    private final Scanner scanner;
    private final WalletDao walletDao = new WalletDao();
    private final TransactionDao transactionDao = new TransactionDao();
    private final ActivityLogDao logDao = new ActivityLogDao();

    public CustomerMenu(Scanner scanner) {
        this.scanner = scanner;
    }

    public void display(user customer) {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("\n=================================");
            System.out.println("        CUSTOMER DASHBOARD       ");
            System.out.println("=================================");
            System.out.println("1. View Wallet Balance");
            System.out.println("2. Request Coin Deposit");
            System.out.println("3. Withdraw Coins");
            System.out.println("4. Transfer Coins to Another Customer");
            System.out.println("5. View My Transaction History");
            System.out.println("6. Logout");
            System.out.print("Choose an option (1-6): ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> viewBalance(customer);
                case "2" -> requestDeposit(customer);
                case "3" -> withdrawCoins(customer);
                case "4" -> transferCoins(customer);
                case "5" -> ConsoleUtil.printTransactions(
                        transactionDao.getByUserId(customer.user_id()), "MY TRANSACTION HISTORY");
                case "6" -> {
                    logDao.logAction(customer.user_id(), "USER_LOGOUT",
                            "Customer " + customer.username() + " (ID: " + customer.user_id() + ") logged out.");
                    System.out.println("Logging out from Customer Dashboard...");
                    loggedIn = false;
                }
                default -> System.out.println("-> [ERROR] Invalid Option. Please choose between 1 and 6.");
            }
        }
    }

    private void viewBalance(user customer) {
        double balance = walletDao.getBalance(customer.user_id());
        System.out.printf("-> Your wallet balance: %.2f coins%n", balance);
    }

    private void requestDeposit(user customer) {
        double amount = ConsoleUtil.readAmount(scanner, "Enter deposit amount (0 to cancel): ");
        if (amount == 0) {
            System.out.println("-> Operation cancelled.");
            return;
        }
        if (transactionDao.requestDeposit(customer.user_id(), amount)) {
            logDao.logAction(customer.user_id(), "DEPOSIT_REQUESTED",
                    "Customer " + customer.user_id() + " requested a deposit of " + String.format("%.2f", amount));
            System.out.println("-> Deposit request submitted. Waiting for staff approval.");
        } else {
            System.out.println("-> Failed to submit deposit request.");
        }
    }

    private void withdrawCoins(user customer) {
        double amount = ConsoleUtil.readAmount(scanner, "Enter withdrawal amount (0 to cancel): ");
        if (amount == 0) {
            System.out.println("-> Operation cancelled.");
            return;
        }
        if (walletDao.withdraw(customer.user_id(), amount)) {
            logDao.logAction(customer.user_id(), "WITHDRAWAL",
                    "Customer " + customer.user_id() + " withdrew " + String.format("%.2f", amount));
            System.out.println("-> Withdrawal successful!");
        } else {
            System.out.println("-> Withdrawal failed (insufficient balance).");
        }
    }

    private void transferCoins(user customer) {
        System.out.print("Enter recipient username (or 'cancel'): ");
        String recipient = scanner.nextLine().trim();
        if (recipient.equalsIgnoreCase("cancel") || recipient.isEmpty()) {
            System.out.println("-> Operation cancelled.");
            return;
        }
        double amount = ConsoleUtil.readAmount(scanner, "Enter amount to transfer (0 to cancel): ");
        if (amount == 0) {
            System.out.println("-> Operation cancelled.");
            return;
        }
        String error = walletDao.transfer(customer.user_id(), recipient, amount);
        if (error == null) {
            logDao.logAction(customer.user_id(), "COIN_TRANSFER",
                    "Customer " + customer.user_id() + " sent " + String.format("%.2f", amount) + " to " + recipient);
            System.out.println("-> Transfer successful!");
        } else {
            System.out.println("-> Transfer failed: " + error);
        }
    }
}
