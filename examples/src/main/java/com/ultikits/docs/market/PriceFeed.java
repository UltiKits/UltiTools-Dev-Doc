package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.PostConstruct;
import com.ultikits.ultitools.annotations.PreDestroy;
import com.ultikits.ultitools.annotations.Service;

import java.net.http.HttpClient;

@Service
public class PriceFeed {
    private HttpClient http;

    @PostConstruct
    public void open() {
        http = HttpClient.newHttpClient();
    }

    @PreDestroy
    public void close() {
        http.shutdownNow();
    }

    boolean isOpen() {
        return http != null && !http.isTerminated();
    }
}
