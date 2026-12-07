package networking;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

/**
 * Standalone launcher for the multiplayer server. Run this class on one computer, then enter
 * the address it prints in the chess app on each computer that wants to play online. This
 * class only starts ChessServer and prints connection help; all game logic lives in ChessServer
 * and GameManager.
 * <p>Usage: run with no arguments for port 8080, or pass a port number as the first argument.
 */
public class ServerMain {
    public static void main(String[] args) throws Exception {
        //Choose the port: 8080 unless one is given on the command line. A non-numeric
        //argument throws NumberFormatException and stops startup.
        int port = 8080;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        //Start the server. start() launches the server's own background thread and returns
        //immediately, so the program keeps running after main finishes. setReuseAddr lets the
        //server restart right away without waiting for the operating system to free the port.
        ChessServer server = new ChessServer(port);
        server.setReuseAddr(true);
        server.start();
        System.out.println("Chess server listening on port " + port);
        //Print every address other computers on the network can use. The server accepts
        //connections on all network interfaces, but players need to know this machine's address, which is not always obvious.
        System.out.println("Enter one of these addresses in the other computer's app:");
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            //Skip adapters that are off, the loopback adapter (reachable only from thiscomputer), and virtual adapters.
            if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
            for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                if (a instanceof Inet4Address) {
                    System.out.println("  ws://" + a.getHostAddress() + ":" + port);
                }
            }
        }
    }
}