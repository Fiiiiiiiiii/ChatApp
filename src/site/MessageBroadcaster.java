package site;

import java.io.PrintWriter;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

//Třída pro broadcast zpráv všem připojeným klientům a používá CopyOnWriteArrayList pro thread-safe operace

public class MessageBroadcaster {
    private final List<ClientHandler> clients;
    private final boolean logMessages;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");
    
    public MessageBroadcaster(boolean logMessages) {
        this.clients = new CopyOnWriteArrayList<>();
        this.logMessages = logMessages;
    }
    
    //přidá nového klienta do seznamu
    public void addClient(ClientHandler client) {
        clients.add(client);
        System.out.println("novy klient pripojen. celkem " + clients.size() + " klientu\n");
    }
    
    //odebere klienta ze seznamu
    public void removeClient(ClientHandler client) {
        clients.remove(client);
        System.out.println("klient odpojen. zbyva  " + clients.size() + " klientu\n");
    }
    
    //pošle zprávu všem připojeným klientům kromě odesílatele
    public void broadcastMessage(String message, ClientHandler sender) {
        String timestamp = "[" + LocalTime.now().format(TIME_FORMATTER) + "]";
        String formattedMessage = timestamp + " " + sender.getClientName() + ": " + message;
        
        if (logMessages) {
            System.out.println(formattedMessage + "\n");
        }
        
        for (ClientHandler client : clients) {
            if (client != sender && client.isConnected()) {
                try {
                    client.sendMessage(formattedMessage);
                } catch (Exception e) {
                    System.err.println("Chyba pri odesilani zpravy klientovi " + client.getClientName() + ": " + e.getMessage());
                }
            }
        }
    }
    
    //pošle systémovou zprávu všem klientům
    public void broadcastSystemMessage(String message) {
        String timestamp = "[" + LocalTime.now().format(TIME_FORMATTER) + "]";
        String formattedMessage = timestamp + " ---- " + message + " ----";
        
        if (logMessages) {
            System.out.println(formattedMessage + "\n");
        }
        
        for (ClientHandler client : clients) {
            if (client.isConnected()) {
                try {
                    client.sendMessage(formattedMessage);
                } catch (Exception e) {
                    System.err.println("Chyba pri odesiláni systemove zpravy: " + e.getMessage());
                }
            }
        }
    }
    
    //vrátí počet připojených klientů
    public int getClientCount() {
        return clients.size();
    }
    
    //Zavře všechna spojení (pro shutdown serveru)
    public void shutdownAll() {
        System.out.println("Zaviram vsechna spojeni");
        for (ClientHandler client : clients) {
            client.disconnect();
        }
        clients.clear();
    }
}

