package com.todoratanasov.jobtracker.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.todoratanasov.jobtracker.config.RateLimitProperties;
import com.todoratanasov.jobtracker.error.TooManyRequestsException;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;

/** A token bucket per client address. */
public class AddressRateLimiter {

  /** Bounds memory under a flood of addresses; an evicted bucket only starts full again. */
  private static final int MAX_ADDRESSES = 100_000;
  private static final int IPV6_PREFIX_BYTES = 8;

  private final RateLimitProperties.Limit limit;
  private final Cache<String, Bucket> buckets;

  public AddressRateLimiter(RateLimitProperties.Limit limit) {
    this.limit = limit;
    // An idle bucket has refilled completely after one period, so dropping it then loses nothing
    this.buckets = Caffeine.newBuilder().expireAfterAccess(limit.period()).maximumSize(MAX_ADDRESSES).build();
  }

  /** Takes one request from the address's bucket, or throws with the wait until the next one. */
  public void consume(String clientAddress) {
    ConsumptionProbe probe = buckets.get(bucketKey(clientAddress), key -> newBucket())
        .tryConsumeAndReturnRemaining(1);
    if (!probe.isConsumed()) {
      throw new TooManyRequestsException(Duration.ofNanos(probe.getNanosToWaitForRefill()));
    }
  }

  private Bucket newBucket() {
    return Bucket.builder()
        .addLimit(bandwidth -> bandwidth.capacity(limit.requests()).refillGreedy(limit.requests(), limit.period()))
        .build();
  }

  // One machine usually holds a whole IPv6 /64 and could rotate through it for a fresh bucket each time
  private static String bucketKey(String clientAddress) {
    InetAddress address = parseLiteral(clientAddress);
    if (address instanceof Inet6Address) {
      return HexFormat.of().formatHex(Arrays.copyOf(address.getAddress(), IPV6_PREFIX_BYTES)) + "::/64";
    }
    return address.getHostAddress();
  }

  // The servlet container always gives an IP literal, which InetAddress parses without a DNS lookup
  private static InetAddress parseLiteral(String clientAddress) {
    try {
      return InetAddress.getByName(clientAddress);
    } catch (UnknownHostException e) {
      throw new IllegalStateException("The client address is not an IP literal: " + clientAddress, e);
    }
  }
}
