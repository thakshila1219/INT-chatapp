package lk.ijse.project;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Dialog;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.awt.*;
import java.awt.Button;
import java.awt.Label;
import java.awt.TextArea;
import java.awt.TextField;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

import static jdk.internal.org.jline.terminal.Terminal.MouseTracking.Button;

public class AuctionClientApp extends Application {
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private boolean isConnected = false;

    private Label lblUsername = new Label("Username: Not Connected");
    private Button btnDisconnect = new Button("Disconnect");

    private Label lblItemName = new Label("Item: Waiting...");
    private Label lblHighestBid = new Label("Current Highest Bid: LKR 0.0");

    private TextArea txtAreaHistory = new TextArea();
    private TextField txtBidAmount = new TextField();
    private Button btnPlaceBid = new Button("Place Bid");

    private String username;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        showLoginDialog();

        if (username == null || username.trim().isEmpty()) {
            Platform.exit();
            return;
        }

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        HBox topBar = new HBox(15, lblUsername, btnDisconnect);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(5, 5, 15, 5));
        lblUsername.setStyle("-font-weight: bold; -fx-font-size: 14px;");
        root.setTop(topBar);

        VBox infoPanel = new VBox(5, lblItemName, lblHighestBid);
        infoPanel.setPadding(new Insets(0, 5, 10, 5));
        lblItemName.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        lblHighestBid.setStyle("-fx-font-size: 15px; -fx-text-fill: green; -fx-font-weight: bold;");

        VBox topContainer = new VBox(topBar, infoPanel);
        root.setTop(topContainer);

        txtAreaHistory.setEditable(false);
        root.setCenter(txtAreaHistory);

        HBox bottomBar = new HBox(10, new Label("Bid Amount (LKR):"), txtBidAmount, btnPlaceBid);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(15, 5, 5, 5));
        txtBidAmount.setPrefWidth(150);
        root.setBottom(bottomBar);

        btnPlaceBid.setOnAction(e -> sendBid());
        btnDisconnect.setOnAction(e -> disconnectFromServer("You have disconnected from the auction."));

        Scene scene = new Scene(root, 500, 400);
        primaryStage.setTitle("Live Auction Client - " + username);
        primaryStage.setScene(scene);

        primaryStage.setOnCloseRequest(e -> disconnectFromServer("Logged out."));
        primaryStage.show();
    }

    private void showLoginDialog() {
        Dialog<GridPane> dialog = new Dialog<>();
        dialog.setTitle("Auction Login");
        dialog.setHeaderText("Enter Server Details & Username to Join");

        ButtonType loginButtonType = new ButtonType("Connect", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(loginButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));

        TextField txtUsername = new TextField();
        txtUsername.setPromptText("Amal");
        TextField txtIp = new TextField("localhost"); // Default IP

        grid.add(new Label("Username:"), 0, 0);
        grid.add(txtUsername, 1, 0);
        grid.add(new Label("Server IP:"), 0, 1);
        grid.add(txtIp, 1, 1);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == loginButtonType) {
                return grid;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(result -> {
            this.username = txtUsername.getText().trim();
            String ip = txtIp.getText().trim();
            if (!this.username.isEmpty()) {
                connectToServer(ip, 6000);
            }
        });
    }

    private void connectToServer(String ip, int port) {
        try {
            socket = new Socket(ip, port);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            isConnected = true;

            lblUsername.SetText("Username: " + username + " (Connected)");

            out.println("JOIN:" + username);

            new Thread(this::listenToServer).start();

        } catch (IOException e) {
            showAlert("Connection Error", "Could not connect to server at " + ip + ":" + port);
            this.username = null;
        }
    }

    private void listenToServer() {
        try {
            String message;
            while (isConnected && (message = in.readLine()) != null) {
                String[] tokens = message.split(":", 3);
                String command = tokens[0];

                Platform.runLater(() -> {
                    if ("INFO".equals(command)) {
                        lblItemName.setText("Item: " + tokens[1] + " (Starting: LKR " + tokens[2] + ")");
                        txtAreaHistory.appendText("[SYSTEM] Connected to Auction for " + tokens[1] + "\n");
                    }
                    else if ("UPDATE".equals(command)) {
                        lblHighestBid.setText("Current Highest Bid: LKR " + tokens[2] + " (" + tokens[1] + ")");
                        txtAreaHistory.appendText("[BID] " + tokens[1] + " placed a bid of LKR " + tokens[2] + "\n");
                    }
                    else if ("REJECTED".equals(command)) {
                        txtAreaHistory.appendText("[REJECTED] " + tokens[1] + "\n");
                    }
                    else if ("AUCTION_END".equals(command)) {
                        txtAreaHistory.appendText("\n===============================\n");
                        txtAreaHistory.appendText("[AUCTION END] Winner is " + tokens[1] + " at LKR " + tokens[2] + "!\n");
                        txtAreaHistory.appendText("===============================\n");

                        lblHighestBid.setText("Auction Ended! Winner: " + tokens[1]);
                        txtBidAmount.setDisable(true);
                        btnPlaceBid.setDisable(true);
                    }
                });
            }
        } catch (IOException e) {
            if (isConnected) {
                Platform.runLater(() -> txtAreaHistory.appendText("[SYSTEM] Connection lost.\n"));
            }
        }
    }

    private void sendBid() {
        String bidText = txtBidAmount.getText().trim();
        if (bidText.isEmpty()) return;

        try {
            double amount = Double.parseDouble(bidText);
            out.println("BID:" + amount);
            txtBidAmount.clear();
        } catch (NumberFormatException e) {
            txtAreaHistory.appendText("[ERROR] Please enter a valid number for bid.\n");
        }
    }

    private void disconnectFromServer(String reason) {
        if (!isConnected) return;
        isConnected = false;

        try {
            if (out != null) out.close();
            if (in != null) in.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            System.out.println("Error while disconnecting: " + e.getMessage());
        }

        txtAreaHistory.appendText("[SYSTEM] " + reason + "\n");
        lblUsername.setText("Username: Not Connected");
        txtBidAmount.setDisable(true);
        btnPlaceBid.setDisable(true);
    }

    private void showAlert(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}