package lk.ijse.project;

import java.io.*;
import java.net.Socket;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private DataInputStream in;
    private DataOutputStream out;
    private String username = "Unknown";

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try {
            in = new DataInputStream(socket.getInputStream());
            out = new DataOutputStream(socket.getOutputStream());

            while (true) {
                String message = in.readUTF().trim();

                if (message.startsWith("JOIN:")) {
                    this.username = message.substring(5);
                    System.out.println("[SERVER LOG] " + username + " joined the auction.");
                    sendMessage(AuctionServer.getItemInfo());
                }
                else if (message.startsWith("BID:")) {
                    try {
                        int bidAmount = Integer.parseInt(message.substring(4).trim());
                        AuctionServer.handleBid(username, bidAmount, this);
                    } catch (NumberFormatException e) {
                        sendMessage("REJECTED:Invalid bid amount format.");
                    }
                }
            }
        } catch (IOException e) {
            System.out.println("[SERVER LOG] " + username + " disconnected.");
        } finally {
            AuctionServer.removeClient(this);
            try {
                socket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void sendMessage(String message) {
        try {
            if (out != null) {
                out.writeUTF(message);
                out.flush();
            }
        } catch (IOException e) {
        }
    }
}