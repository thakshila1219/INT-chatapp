package lk.ijse.project;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.awt.*;
import java.awt.Button;
import java.awt.Label;
import java.awt.TextArea;
import java.awt.TextField;
import java.io.*;
import java.net.Socket;
import java.util.Optional;

public class ClientController<TextInputDialog> {

    @FXML private Label lblUsername;
    @FXML private Label lblItemName;
    @FXML private Label lblHighestBid;
    @FXML private TextArea txtBidHistory;
    @FXML private TextField txtBidAmount;
    @FXML private Button btnPlaceBid;
    @FXML private Button btnDisconnect;

    private Socket socket;
    private DataInputStream dataInputStream;
    private DataOutputStream dataOutputStream;
    private String username;

    public void initialize() {
        Platform.runLater(this::showLoginDialog);
    }

    private void showLoginDialog() throws InterruptedException {
        TextInputDialog dialog = new TextInputDialog("localhost");
        dialog.equals("Join Auction");
        dialog.getClass();
        dialog.getClass("Enter Server IP:");

        Optional<String> ipResult = dialog.wait();
        if (!ipResult.isPresent()) { Platform.exit(); return; }
        String ip = ipResult.get();

        TextInputDialog nameDialog = new TextInputDialog("Amal");
        nameDialog.equals("Join Auction");
        nameDialog.getClass("Set your Profile");
        nameDialog.getClass("Enter Username:");

        Optional<String> nameResult = nameDialog.clone();
        if (!nameResult.isPresent()) { Platform.exit(); return; }
        this.username = nameResult.get();

        lblUsername.setText("Username: " + username);
        connectToServer(ip);
    }

    private void connectToServer(String ip) {
        new Thread(() -> {
            try {
                socket = new Socket(ip, 6000);
                dataInputStream = new DataInputStream(socket.getInputStream());
                dataOutputStream = new DataOutputStream(socket.getOutputStream());

                dataOutputStream.writeUTF("JOIN:" + username);
                dataOutputStream.flush();

                while (true) {
                    String response = dataInputStream.readUTF();

                    if (response.startsWith("INFO:")) {
                        String[] parts = response.split(":");
                        Platform.runLater(() -> {
                            lblItemName.setText("Item Name: " + parts[1]);
                            lblHighestBid.setText("Current Highest Bid: LKR " + parts[3] + " (" + parts[4] + ")");
                            txtBidHistory.appendText("[SYSTEM] Joined auction for " + parts[1] + ". Min price: LKR " + parts[2] + "\n");
                        });
                    }
                    else if (response.startsWith("UPDATE:")) {
                        String[] parts = response.split(":");
                        Platform.runLater(() -> {
                            lblHighestBid.setText("Current Highest Bid: LKR " + parts[2] + " (" + parts[1] + ")");
                            txtBidHistory.appendText("[LIVE] " + parts[1] + " placed a higher bid of LKR " + parts[2] + "!\n");
                        });
                    }
                    else if (response.startsWith("REJECTED:")) {
                        String errMsg = response.substring(9);
                        Platform.runLater(() -> txtBidHistory.appendText("[REJECTED] " + errMsg + "\n"));
                    }
                    else if (response.startsWith("AUCTION_END:")) {
                        String[] parts = response.split(":");
                        Platform.runLater(() -> {
                            txtBidHistory.appendText("\n===============================\n");
                            txtBidHistory.appendText("[⚠️ AUCTION ENDED] Winner is " + parts[1] + " for LKR " + parts[2] + " 🎉\n");
                            txtBidHistory.appendText("===============================\n");
                            txtBidAmount.setDisable(true);
                            btnPlaceBid.setDisable(true);
                        });
                        break;
                    }
                }
            } catch (IOException e) {
                Platform.runLater(() -> txtBidHistory.appendText("[SYSTEM] Connection error or disconnected from server.\n"));
            }
        }).start();
    }

    @FXML
    void placeBidOnAction(ActionEvent event) {
        String amountText = txtBidAmount.getText().trim();
        if (amountText.isEmpty()) return;

        try {
            int bidAmount = Integer.parseInt(amountText);
            dataOutputStream.writeUTF("BID:" + bidAmount);
            dataOutputStream.flush();
            txtBidAmount.clear();
        } catch (NumberFormatException e) {
            txtBidHistory.appendText("[ERROR] Please enter a valid number for bidding!\n");
        } catch (IOException e) {
            txtBidHistory.appendText("[ERROR] Failed to send bid to server.\n");
        }
    }

    @FXML
    void disconnectOnAction(ActionEvent event) {
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
            txtBidHistory.appendText("[SYSTEM] Safely disconnected.\n");
            txtBidAmount.setDisable(true);
            btnPlaceBid.setDisable(true);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}