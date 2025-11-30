package site;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.SocketException;

//Třída pro obsluhu jednoho klienta v samostatném vlákně. Implementuje runnable pro běh v threadPool
public class ClientHandler implements Runnable {
    private final Socket clientSocket;
    private final MessageBroadcaster broadcaster;
    private String clientName; //ne final protože se nastaví po přijetí nick
    private final int clientId;

    private PrintWriter out;
    private BufferedReader in;
    private boolean connected;
    
    public ClientHandler(Socket socket, MessageBroadcaster broadcaster, int clientId) {
        this.clientSocket = socket;
        this.broadcaster = broadcaster;
        this.clientId = clientId;
        this.clientName = "Klient-" + clientId; //fallback, dokud nepřijde nick
        this.connected = true;
    }
    
    @Override
    public void run() {
        try {
            //Inicializace input output streamů
            in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            out = new PrintWriter(clientSocket.getOutputStream(), true);
            
            //První zpráva musí být nick:jmeno
            String firstLine = in.readLine();
            if (firstLine == null || !firstLine.startsWith("NICK:")) {
                sendMessage("Chyba: Prvni zprava musi byt NICK:jmeno");
                disconnect();
                return;
            }
            
            //Extrahuj nickname
            clientName = firstLine.substring(5).trim();
            if (clientName.isEmpty()) {
                clientName = "Klient-" + clientId; //fallback
            }
            
            //přidání do broadcasteru
            broadcaster.addClient(this);
            
            sendMessage("Vitej na serveru! Jsi pripojen jako " + clientName + "\n");
            broadcaster.broadcastSystemMessage(clientName + " se pripojil");
            
            //Hlavní smyčka pro příjem zpráv
            String inputLine;
            while (connected && (inputLine = in.readLine()) != null) {
                if (inputLine.trim().isEmpty()) {
                    continue;
                }
                if (inputLine.equals("QUIT")) {
                    sendMessage("Odpojuji...");
                    break;
                }
                //broadcast ostatním
                broadcaster.broadcastMessage(inputLine, this);
            }
            
        } catch (SocketException e) {
            //vodpojil kabel
            System.err.println(clientName + " odpojen (asi si odpojil kabel): " + e.getMessage());
        } catch (IOException e) {
            System.err.println("Chyba pri komunikaci s " + clientName + ": " + e.getMessage());
        } finally {
            disconnect();
        }
    }
    
    //odešle zprávu tomuhle klientovi
    public void sendMessage(String message) {
        if (out != null && connected) {
            out.println(message);
        }
    }
    
    //Odpojí klienta a zavře všechny zdroje
    public void disconnect() {
        if (!connected) {
            return;
        }
        
        connected = false;
        broadcaster.removeClient(this);
        broadcaster.broadcastSystemMessage(clientName + " se odpojil");
        
        //Zavření všech zdrojů
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (clientSocket != null && !clientSocket.isClosed()) {
                clientSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Chyba pri zavirani spojeni: " + e.getMessage());
        }
        
        System.out.println(clientName + " byl uspesne odpojen");
    }
    
    public String getClientName() {
        return clientName;
    }
    
    public boolean isConnected() {
        return connected && !clientSocket.isClosed();
    }
}

