package site;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

//Multi thread chat server. Jde více klientů současně, byl to pain. Používá ThreadPool pro efektivní správu vláken
public class Server {
    private static MessageBroadcaster broadcaster;
    private static ExecutorService threadPool;
    private static AtomicInteger clientIdCounter = new AtomicInteger(0);
    private static volatile boolean running = true;

    private static final int PORT = 12345;
    private static final int MAX_CLIENTS = 10;
    private static final int THREAD_POOL_SIZE = 20;
    private static final boolean LOG_MESSAGES = true;

    public static void main(String[] args) {
        //Inicializace broadcasteru
        broadcaster = new MessageBroadcaster(LOG_MESSAGES);
        
        //thread pool
        threadPool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        
        //Přidání shutdown hooku pro korektní ukončení
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nVypinam server...");
            shutdown();
        }));
 
        System.out.println("Chat server spusten");
        System.out.println("Port: " + PORT);
        System.out.println("Max klientu: " + MAX_CLIENTS);
        System.out.println("Thread pool: " + THREAD_POOL_SIZE);
        System.out.println("Cekam na pripojeni...\n");
        
        //Spuštění serveru
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            serverSocket.setSoTimeout(1000); //timeout pro možnost kontroly running flag
            
            while (running) {
                try {
                    //Přijmutí nového klienta
                    Socket clientSocket = serverSocket.accept();
                    
                    //Kontrola limitu
                    if (broadcaster.getClientCount() >= MAX_CLIENTS) {
                        System.out.println("Zamitnuto pripojeni - dosazen limit klientu\n");
                        clientSocket.close();
                        continue;
                    }
                    
                    //Vytvoření handleru a přidání do thread poolu
                    int clientId = clientIdCounter.incrementAndGet();
                    ClientHandler handler = new ClientHandler(clientSocket, broadcaster, clientId);
                    threadPool.execute(handler);
                    
                } catch (SocketTimeoutException e) {
                    //timeout je záměrný - umožňuje kontrolu running flag nebo takhle to vysvětlil ai takže nvm
                    //prej to není chyba, takže neloguju
                } catch (SocketException e) {
                    if (running) {
                        System.err.println("Chyba socketu: " + e.getMessage());
                    }
                } catch (IOException e) {
                    if (running) {
                        System.err.println("Chyba pri prijimani klienta: " + e.getMessage());
                    }
                }
            }
            
        } catch (IOException e) {
            System.err.println("Kriticka chyba serveru: " + e.getMessage());
            e.printStackTrace();
        } finally {
            shutdown();
        }
    }
    
    //Korektně vypne server a uklidí zdroje
    private static void shutdown() {
        running = false;
        
        //zavření všech klientských spojení
        if (broadcaster != null) {
            broadcaster.shutdownAll();
        }
        
        //vypnutí thread poolu
        if (threadPool != null && !threadPool.isShutdown()) {
            threadPool.shutdown();
            try {
                if (!threadPool.awaitTermination(5, TimeUnit.SECONDS)) {
                    threadPool.shutdownNow();
                }
            } catch (InterruptedException e) {
                threadPool.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        
        System.out.println("Server ukoncen");
    }
}
