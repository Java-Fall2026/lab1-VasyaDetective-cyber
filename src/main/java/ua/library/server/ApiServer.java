package ua.library.server;

import jakarta.servlet.DispatcherType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.eclipse.jetty.ee10.servlet.FilterHolder;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import ua.library.repository.BookRepository;
import ua.library.repository.ReaderRepository;
import ua.library.storage.ObjectMapperFactory;

import java.util.EnumSet;
import java.util.Objects;

public class ApiServer {
    private final int requestedPort;
    private final ValidatorFactory validatorFactory;
    private final BookServlet bookServlet;
    private final ReaderServlet readerServlet;
    private final FallbackServlet fallbackServlet;
    private final ErrorHandlingFilter errorHandlingFilter;
    private final RequestLoggingFilter loggingFilter;
    private Server server;
    private int actualPort = -1;

    public ApiServer(int port, BookRepository books, ReaderRepository readers) {
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 0 and 65535, got: " + port);
        }
        Objects.requireNonNull(books, "Book repository must not be null");
        Objects.requireNonNull(readers, "Reader repository must not be null");
        this.requestedPort = port;

        this.validatorFactory = Validation.buildDefaultValidatorFactory();
        Validator validator = validatorFactory.getValidator();
        JsonSupport json = new JsonSupport(ObjectMapperFactory.json(), validator);
        this.bookServlet = new BookServlet(books, json);
        this.readerServlet = new ReaderServlet(readers, json);
        this.fallbackServlet = new FallbackServlet();
        this.errorHandlingFilter = new ErrorHandlingFilter(json);
        this.loggingFilter = new RequestLoggingFilter();
    }

    public synchronized void start() throws Exception {
        if (server != null) {
            throw new IllegalStateException("Server is already running");
        }
        Server jetty = new Server();
        ServerConnector connector = new ServerConnector(jetty);
        connector.setPort(requestedPort);
        jetty.addConnector(connector);

        ServletContextHandler context = new ServletContextHandler();
        context.setContextPath("/");
        context.addFilter(new FilterHolder(loggingFilter), "/*", EnumSet.of(DispatcherType.REQUEST));
        context.addFilter(new FilterHolder(errorHandlingFilter), "/*", EnumSet.of(DispatcherType.REQUEST));
        context.addServlet(new ServletHolder(bookServlet), "/api/books/*");
        context.addServlet(new ServletHolder(readerServlet), "/api/readers/*");
        context.addServlet(new ServletHolder(fallbackServlet), "/");
        jetty.setHandler(context);

        jetty.start();
        this.server = jetty;
        this.actualPort = connector.getLocalPort();
    }

    public synchronized void stop() throws Exception {
        try {
            if (server != null) {
                server.stop();
                server = null;
            }
        } finally {
            validatorFactory.close();
        }
    }

    public synchronized int port() {
        if (actualPort < 0) {
            throw new IllegalStateException("Server has not been started");
        }
        return actualPort;
    }
}