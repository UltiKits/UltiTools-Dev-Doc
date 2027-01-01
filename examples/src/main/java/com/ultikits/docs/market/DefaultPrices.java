package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.aop.ExceptionHandler;

import java.lang.reflect.Method;
import java.util.List;

@Service
public class DefaultPrices implements ExceptionHandler {
    @Override
    public Object handleException(Throwable failure, Object target,
                                  Method method, Object[] args) {
        return List.of("bread 5", "map 20");
    }
}
