package com.insurance.onboarding.infrastructure.ml;

import java.io.ByteArrayOutputStream;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/**
 * Accumulates an HTTP response body while enforcing
 * a maximum permitted number of bytes.
 *
 * The subscriber completes only after the entire
 * response body has been received.
 */
final class BoundedResponseBodySubscriber
        implements HttpResponse.BodySubscriber<byte[]> {

    private final int maximumBytes;
    private final ByteArrayOutputStream output;
    private final CompletableFuture<byte[]> body = new CompletableFuture<>();

    private Flow.Subscription subscription;

    BoundedResponseBodySubscriber(int maximumBytes) {

        if (maximumBytes <= 0) {
            throw new IllegalArgumentException(
                    "Maximum response size must be positive"
            );
        }

        this.maximumBytes = maximumBytes;
        this.output = new ByteArrayOutputStream(Math.min(maximumBytes, 4096));
    }

    @Override
    public CompletionStage<byte[]> getBody() {
        return body;
    }

    @Override
    public void onSubscribe(Flow.Subscription subscription) {

        Objects.requireNonNull(subscription);

        if (this.subscription != null) {
            subscription.cancel();
            return;
        }

        this.subscription = subscription;
        subscription.request(1);
    }

    @Override
    public void onNext(List<ByteBuffer> buffers) {

        if (body.isDone()) {
            return;
        }

        /*
         * Check the size before allocating or copying
         * additional response bytes.
         */
        long remainingCapacity = maximumBytes - output.size();

        for (ByteBuffer buffer : buffers) {

            remainingCapacity -= buffer.remaining();

            if (remainingCapacity < 0) {
                body.completeExceptionally(new MlResponseTooLargeException());
                subscription.cancel();
                return;
            }
        }

        for (ByteBuffer buffer : buffers) {

            byte[] bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
            output.writeBytes(bytes);
        }

        subscription.request(1);
    }

    @Override
    public void onError(Throwable throwable) {
        body.completeExceptionally(throwable);
    }

    @Override
    public void onComplete() {
        body.complete(output.toByteArray());
    }
}