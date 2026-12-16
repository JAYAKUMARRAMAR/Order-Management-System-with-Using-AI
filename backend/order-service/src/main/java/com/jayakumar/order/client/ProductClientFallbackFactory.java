package com.jayakumar.order.client;

import com.jayakumar.order.exception.DownstreamServiceException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class ProductClientFallbackFactory
        implements FallbackFactory<ProductClient> {

        private static final Logger log =
            Logger.getLogger(ProductClientFallbackFactory.class.getName());

    @Override
    public ProductClient create(Throwable cause) {

        log.log(Level.SEVERE, "Product Service Feign call failed.", cause);

        return (id, authorization) -> {
            throw new DownstreamServiceException(
                    "Product Service call failed: "
                            + cause.getClass().getSimpleName()
                            + ": " + cause.getMessage()
            );
        };
    }
}
