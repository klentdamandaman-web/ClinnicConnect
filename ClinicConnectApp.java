package clinicconnect;

import clinicconnect.service.ClinicService;
import clinicconnect.web.WebServer;

/**
 * Program entry point: java -cp out clinicconnect.ClinicConnectApp [port] [data-file]
 * Starts the web server on localhost and prints the address to open in a browser.
 */
public class ClinicConnectApp {
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        String path = args.length > 1 ? args[1] : "clinicconnect-data.txt";
        ClinicService service = ClinicService.openOrCreate(path);
        WebServer server = new WebServer(service, port);
        server.start();
        System.out.println("ClinicConnect is running. Open http://localhost:" + server.port() + " in a web browser. Press Ctrl+C to stop.");
    }
}
