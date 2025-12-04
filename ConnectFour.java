import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.Scanner;

public class ConnectFour {

    static final int PORT = 8000;

    public static void main(String[] args) {
        startServer();
        startClient();
    }

    static void startServer() {
        try {
            ServerSocket ss = new ServerSocket(PORT);
            System.out.println("Server started. Waiting for RED...");
            Socket s1 = ss.accept();
            PrintWriter out1 = new PrintWriter(s1.getOutputStream(), true);
            BufferedReader in1 = new BufferedReader(new InputStreamReader(s1.getInputStream()));
            out1.println("ROLE:RED");
            System.out.println("RED connected.");

            System.out.println("Waiting for BLACK...");
            Socket s2 = ss.accept();
            PrintWriter out2 = new PrintWriter(s2.getOutputStream(), true);
            BufferedReader in2 = new BufferedReader(new InputStreamReader(s2.getInputStream()));
            out2.println("ROLE:BLACK");
            System.out.println("BLACK connected.");

            out1.println("STATUS:YOUR_TURN");
            out2.println("STATUS:RED_TURN");

            new Thread(() -> relay(in1, out1, out2)).start();
            new Thread(() -> relay(in2, out2, out1)).start();
        } catch (Exception e) { }
    }

    static void relay(BufferedReader in, PrintWriter self, PrintWriter other) {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                other.println(line);
                other.flush();
                self.println(line);
                self.flush();
            }
        } catch (Exception e) {
            other.println("DISCONNECT");
            other.flush();
        }
    }

    static void startClient() {
        try {
            Scanner console = new Scanner(System.in);
            System.out.print("Enter the IP address of server: ");
            String ip = console.nextLine().trim();

            Socket socket = new Socket(ip, PORT);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            Board board = new Board(out);

            JFrame f = new JFrame("Connect Four");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.add(board);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);

            new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        if (line.startsWith("ROLE:")) {
                            String role = line.substring(5);
                            if (role.equals("RED")) board.player = 1;
                            else board.player = 2;
                            System.out.println("You have connected as " + role);
                            if (board.player == 1) {
                                board.status = "WAITING FOR BLACK TO CONNECT.";
                            } else {
                                board.status = "RED'S TURN.";
                            }
                            board.repaint();
                        } else if (line.startsWith("STATUS:")) {
                            String s = line.substring(7);
                            if (s.equals("YOUR_TURN")) {
                                board.turn = true;
                                board.status = "YOUR TURN.";
                            } else if (s.equals("RED_TURN")) {
                                board.turn = false;
                                board.status = "RED'S TURN.";
                            } else if (s.equals("BLACK_TURN")) {
                                board.turn = false;
                                board.status = "BLACK'S TURN.";
                            }
                            board.repaint();
                        } else if (line.startsWith("MOVE:")) {
                            String[] p = line.split(":");
                            int col = Integer.parseInt(p[1]);
                            int who = Integer.parseInt(p[2]);
                            board.applyMove(col, who);
                        } else if (line.equals("RESET")) {
                            board.resetBoard();
                        } else if (line.equals("DISCONNECT")) {
                            board.showDisconnect();
                            break;
                        }
                    }
                } catch (Exception e) { }
            }).start();

        } catch (Exception e) { }
    }

    static class Board extends JPanel {
        int rows = 6;
        int cols = 7;
        int[][] grid = new int[rows][cols];
        int player = 0;
        boolean turn = false;
        boolean over = false;
        String status = "WAITING FOR BLACK TO CONNECT.";
        PrintWriter out;

        Board(PrintWriter out) {
            this.out = out;
            setPreferredSize(new Dimension(900, 700));
            setBackground(new Color(255, 230, 0));
            setFocusable(true);

            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        if (!turn || over || player == 0) return;
                        int w = getWidth() - 100;
                        int h = getHeight() - 150;
                        int size = Math.min(w / cols, h / rows);
                        int offX = (getWidth() - size * cols) / 2;
                        int col = (e.getX() - offX) / size;
                        if (col < 0 || col >= cols) return;
                        if (grid[0][col] != 0) return;
                        out.println("MOVE:" + col + ":" + player);
                        out.flush();
                        turn = false;
                    }
                }
            });

            addKeyListener(new KeyAdapter() {
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_R && over) {
                        out.println("RESET");
                        out.flush();
                    }
                }
            });
        }

        void applyMove(int col, int who) {
            for (int r = rows - 1; r >= 0; r--) {
                if (grid[r][col] == 0) {
                    grid[r][col] = who;
                    break;
                }
            }

            if (win(who)) {
                over = true;
                if (who == player) status = "YOU WIN. Press R to restart.";
                else status = "YOU LOSE. Press R to restart.";
            } else if (full()) {
                over = true;
                status = "TIE GAME. Press R to restart.";
            } else {
                turn = (who != player);
                if (turn) status = "YOUR TURN.";
                else status = (player == 1 ? "BLACK'S TURN." : "RED'S TURN.");
            }
            repaint();
        }

        void resetBoard() {
            over = false;
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols; c++)
                    grid[r][c] = 0;
            turn = (player == 1);
            if (turn) status = "YOUR TURN.";
            else status = "RED'S TURN.";
            repaint();
        }

        void showDisconnect() {
            new Thread(() -> {
                for (int i = 5; i >= 1; i--) {
                    status = "Opponent disconnected. Closing in " + i + "...";
                    repaint();
                    try {
                        Thread.sleep(1000);
                    } catch (Exception e) { }
                }
                System.exit(0);
            }).start();
        }

        boolean full() {
            for (int c = 0; c < cols; c++)
                if (grid[0][c] == 0) return false;
            return true;
        }

        boolean win(int p) {
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols - 3; c++)
                    if (grid[r][c] == p && grid[r][c+1] == p && grid[r][c+2] == p && grid[r][c+3] == p)
                        return true;

            for (int c = 0; c < cols; c++)
                for (int r = 0; r < rows - 3; r++)
                    if (grid[r][c] == p && grid[r+1][c] == p && grid[r+2][c] == p && grid[r+3][c] == p)
                        return true;

            for (int r = 0; r < rows - 3; r++)
                for (int c = 0; c < cols - 3; c++)
                    if (grid[r][c] == p && grid[r+1][c+1] == p && grid[r+2][c+2] == p && grid[r+3][c+3] == p)
                        return true;

            for (int r = 3; r < rows; r++)
                for (int c = 0; c < cols - 3; c++)
                    if (grid[r][c] == p && grid[r-1][c+1] == p && grid[r-2][c+2] == p && grid[r-3][c+3] == p)
                        return true;

            return false;
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;

            g2.setColor(Color.BLUE.darker());
            g2.setFont(new Font("Arial", Font.BOLD, 32));
            g2.drawString(status, 50, 60);

            int w = getWidth() - 100;
            int h = getHeight() - 150;
            int size = Math.min(w / cols, h / rows);
            int offX = (getWidth() - size * cols) / 2;
            int offY = 120;

            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    int x = offX + c * size;
                    int y = offY + r * size;
                    g2.setColor(Color.WHITE);
                    g2.fillOval(x, y, size - 8, size - 8);
                    if (grid[r][c] == 1) {
                        g2.setColor(Color.RED);
                        g2.fillOval(x, y, size - 8, size - 8);
                    } else if (grid[r][c] == 2) {
                        g2.setColor(Color.BLACK);
                        g2.fillOval(x, y, size - 8, size - 8);
                    }
                }
            }
        }
    }
}
