package lk.ijse.project;

import lk.ijse.project.ClientHandler;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class AuctionServer {
    private static final int PORT = 6000;

    private static final String ITEM_NAME = "Vintage Watch";
    private static final int STARTING_PRICE = 5000;
    private static int currentHighestBid = STARTING_PRICE;
    private static String highestBidder = "None";
    private static boolean isAuctionActive = true;

    private static final List<ClientHandler> clients = new ArrayList<>();

    public static void main(String[] args) {
        System.out.println("=== AUCTION SERVER STARTED ===");
        System.out.println("Item: " + ITEM_NAME + " | Starting Price: LKR " + STARTING_PRICE);
        System.out.println("Type 'END' in the console to close the auction.\n-----------------------------------");

        new Thread(() -> {
            Scanner scanner = new Scanner(System.in);
            while (isAuctionActive) {
                String command = scanner.nextLine().trim();
                if (command.equalsIgnoreCase("END")) {
                    isAuctionActive = false;
                    System.out.println("[SERVER LOG] Auction ended by operator.");
                    broadcast("AUCTION_END:" + highestBidder + ":" + currentHighestBid);
                    break;
                }
            }
        }).start();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (isAuctionActive) {
                Socket socket = serverSocket.accept();
                System.out.println("[SERVER LOG] New client trying to connect...");
                ClientHandler handler = new ClientHandler(socket);
                clients.add(handler);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            if (!isAuctionActive) {
                System.out.println("[SERVER LOG] Server socket closed safely.");
            } else {
                System.out.println("[SERVER LOG] Server error: " + e.getMessage());
            }
        }
    }

    public static synchronized void broadcast(String message) {
        for (ClientHandler client : clients) {
            client.sendMessage(message);
        }
    }

    public static synchronized void handleBid(String bidderName, int bidAmount, ClientHandler sender) {
        if (!isAuctionActive) {
            sender.sendMessage("REJECTED:Auction has already ended!");
            return;
        }

        if (bidAmount > currentHighestBid) {
            currentHighestBid = bidAmount;
            highestBidder = bidderName;
            System.out.println("[VALID BID] " + bidderName + " placed LKR " + bidAmount);
            broadcast("UPDATE:" + bidderName + ":" + bidAmount);
        } else {
            System.out.println("[INVALID BID] " + bidderName + " bid LKR " + bidAmount + " (Too Low)");
            sender.sendMessage("REJECTED:Your bid is too low! Must be higher than LKR " + currentHighestBid);
        }
    }

    public static synchronized void removeClient(ClientHandler client) {
        clients.remove(client);
    }

    public static String getItemInfo() {
        return "INFO:" + ITEM_NAME + ":" + STARTING_PRICE + ":" + currentHighestBid + ":" + highestBidder;
    }
}