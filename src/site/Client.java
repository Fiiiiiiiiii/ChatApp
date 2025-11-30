package site;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;

//Chat klient, přijme zprávy od ostatních klientů. Používá samostatné vlákno pro čtení zpráv ze serveru

public class Client {
    private static volatile boolean running = true;
    private static volatile boolean connected = false;
    private static String nickname = null;
    private static final int DEFAULT_PORT = 12345;
    
    public static void main(String[] args) {
        BufferedReader userIn = new BufferedReader(new InputStreamReader(System.in));
        
        System.out.println("Chat client");
        
        //command mode, čeká na /nick a /join
        try {
            while (running) {
                if (!connected) {
                    System.out.println("\nPrikazy:");
                    System.out.println("  /nick <jmeno>  - nastav nickname");
                    System.out.println("  /join <ip>     - pripoj se na server");
                    System.out.println("  /exit          - ukonci program\n");
                }
                
                while (!connected && running) {
                    System.out.print("> ");
                    String command = userIn.readLine();
                    
                    if (command == null || command.trim().isEmpty()) {
                        continue;
                    }
                    
                    command = command.trim();
                    
                    //Jméno
                    if (command.startsWith("/nick ")) {
                        String newNick = command.substring(6).trim();
                        if (newNick.isEmpty() || newNick.contains(" ")) {
                            System.out.println("Chyba: Nickname nesmi byt prazdny ani obsahovat mezery!");
                        } else if (newNick.length() > 20) {
                            System.out.println("Chyba: Nickname musi byt max 20 znaku!");
                        } else {
                            nickname = newNick;
                            System.out.println("Nickname nastaven: " + nickname);
                        }
                    }
                    //adresa
                    else if (command.startsWith("/join ")) {
                        if (nickname == null) {
                            System.out.println("Chyba: Nejdriv si nastav nickname pres /nick <jmeno>");
                            continue;
                        }
                        
                        String host = command.substring(6).trim();
                        if (host.isEmpty()) {
                            System.out.println("Chyba: Zadej IP adresu (napr. /join 127.0.0.1)");
                            continue;
                        }
                        
                        //pokus o připojení
                        connectToServer(host, DEFAULT_PORT, userIn);
                        //po odpojeni se vrati sem do command mode
                    }
                    //exit
                    else if (command.equalsIgnoreCase("/exit")) {
                        System.out.println("Ukoncuji klienta...");
                        running = false;
                        break;
                    }
                    else {
                        System.out.println("Neznamy prikaz. Pouzij /nick, /join nebo /exit");
                    }
                }
            }
            
        } catch (IOException e) {
            System.err.println("Chyba pri cteni vstupu: " + e.getMessage());
        } finally {
            try {
                if (userIn != null) userIn.close();
            } catch (IOException e) {
                //snad nenastane chyba :)
            }
        }
    }
    
    //Připojí se na server a spustí chat
    private static void connectToServer(String host, int port, BufferedReader userIn) {
        Socket socket = null;
        PrintWriter out = null;
        BufferedReader in = null;
        
        try {
            //Připojení k serveru
            System.out.println("Pripojuji se k serveru " + host + ", port: " + port);
            socket = new Socket(host, port);
            connected = true;
            
            System.out.println("Pripojeno k chat serveru");
            System.out.println("Jsi pripojen jako: " + nickname);
            System.out.println("Prikazy:");
            System.out.println("  /quit - odpoj se (muzes se pripojit znovu)");
            System.out.println("  /exit - ukonci klienta uplne\n");
            
            //Inicializace streamů
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            
            //Pošle nickname jako první zprávu
            out.println("NICK:" + nickname);
            
            //Vytvoření vlákna pro příjem zpráv ze serveru
            final BufferedReader serverReader = in;
            Thread receiverThread = new Thread(new MessageReceiver(serverReader));
            receiverThread.setDaemon(true);
            receiverThread.start();
            
            //Hlavní smyčka pro odesílání zpráv
            String userLine;
            while (running && connected && (userLine = userIn.readLine()) != null) {
                if (userLine.trim().isEmpty()) {
                    continue;
                }
                
                //Příkaz pro odpojení (neukončí klienta)
                if (userLine.equalsIgnoreCase("/quit")) {
                    out.println("QUIT");
                    connected = false;
                    System.out.println("\nOdpojen od serveru. Muzes zmenit nickname nebo se pripojit znovu.");
                    break;
                }
                
                //Příkaz pro úplné ukončení
                if (userLine.equalsIgnoreCase("/exit")) {
                    out.println("QUIT");
                    running = false;
                    connected = false;
                    break;
                }
                
                //odeslání zprávy
                out.println(userLine);
            }
            
        } catch (ConnectException e) {
            System.err.println("Nepodarilo se pripojit k serveru!");
            System.err.println("Zkontroluj, zda server bezi na " + host + ":" + port);
            connected = false;
        } catch (UnknownHostException e) {
            System.err.println("Neznamy host: " + host);
            System.err.println("Zkontroluj ip adresu serveru");
            connected = false;
        } catch (SocketException e) {
            if (running && connected) {
                System.err.println("Spojeni se serverem preruseno: " + e.getMessage());
            }
            connected = false;
        } catch (IOException e) {
            System.err.println("Chyba pri komunikaci: " + e.getMessage());
            connected = false;
        } finally {
            //Korektní ukončení a zavření zdrojů tohoto připojení
            cleanup(socket, out, in, null);
            connected = false;
            //po odpojeni se vrati do command mode v main()
        }
    }
    
    //uklidí všechny zdroje
    private static void cleanup(Socket socket, PrintWriter out, BufferedReader in, BufferedReader userIn) {
        try {
            if (out != null) out.close();
            if (in != null) in.close();
            if (userIn != null) userIn.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            System.err.println("Chyba pri zavirani zdroju: " + e.getMessage());
        }
    }
    
    //vlákno pro příjem zpráv ze serveru
    private static class MessageReceiver implements Runnable {
        private final BufferedReader in;
        
        public MessageReceiver(BufferedReader in) {
            this.in = in;
        }
        
        @Override
        public void run() {
            try {
                String message;
                while (connected && running && (message = in.readLine()) != null) {
                    System.out.println(message);
                }
            } catch (SocketException e) {
                //Stream zavren, normalni pri /quit, tak nehlasim chybu pokud jsme disconnected
                if (connected && running) {
                    System.err.println("\nSpojeni se serverem bylo ztraceno");
                    connected = false;
                }
            } catch (IOException e) {
                //Stream zavřen, normalni pri odpojeni, nehlasim chybu pokud jsme disconnected
                if (connected && running && !e.getMessage().contains("Stream closed")) {
                    System.err.println("\nChyba pri cteni ze serveru: " + e.getMessage());
                    connected = false;
                }
            }
        }
    }
}
