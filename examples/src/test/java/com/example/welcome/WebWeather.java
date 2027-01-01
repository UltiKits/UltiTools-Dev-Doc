package com.example.welcome;

import com.ultikits.ultitools.annotations.Service;

/** Stands for a service that asks a web API. */
@Service
public class WebWeather implements Weather {
    @Override
    public String today() {
        throw new IllegalStateException("No network in this example");
    }
}
