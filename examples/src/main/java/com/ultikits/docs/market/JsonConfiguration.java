package com.ultikits.docs.market;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.ultikits.ultitools.annotations.Bean;
import com.ultikits.ultitools.annotations.Configuration;

@Configuration
public class JsonConfiguration {
    @Bean
    public Gson gson() {
        return new GsonBuilder().setPrettyPrinting().create();
    }
}
