package com.scc.ui;

import com.scc.model.Transaction;

import java.util.List;
import java.util.Scanner;

public final class ConsoleUtil {

    private ConsoleUtil() {
    }

    public static int readInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("-> [ERROR] Invalid numeric format. Please enter a valid number.");
            }
        }
    }

    /** Re-prompts until a positive amount is typed. Returns 0 when the user enters 0 to cancel. */
    public static double readAmount(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                double value = Double.parseDouble(input);
                if (!Double.isFinite(value) || value < 0) {
                    System.out.println("-> [ERROR] Amount must be a positive number.");
                    continue;
                }
                return Math.round(value * 100.0) / 100.0;
            } catch (NumberFormatException e) {
                System.out.println("-> [ERROR] Invalid amount. Please enter a number such as 50 or 12.5.");
            }
        }
    }

    public static void printTransactions(List<Transaction> list, String title) {
        System.out.println("\n========================= " + title + " =========================");
        if (list.isEmpty()) {
            System.out.println("-> No Records Found");
            return;
        }
        System.out.printf("%-5s | %-15s | %-12s | %-10s | %-10s | %-19s%n",
                "ID", "User", "Type", "Amount", "Status", "Date");
        System.out.println("-".repeat(86));
        for (Transaction t : list) {
            System.out.printf("%-5d | %-15s | %-12s | %-10.2f | %-10s | %-19s%n",
                    t.txnId(), t.username(), t.type(), t.amount(), t.status(), t.createdAt());
        }
        System.out.println("-".repeat(86));
    }
}
s