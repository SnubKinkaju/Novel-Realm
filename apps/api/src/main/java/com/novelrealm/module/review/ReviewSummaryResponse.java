package com.novelrealm.module.review;

import java.util.Map;

/**
 * The average, the count and the distribution of the ratings of a novel. The distribution always holds the five
 * ratings, from 5 down to 1, at zero when nobody gave one, so that the client draws the histogram as it comes.
 */
record ReviewSummaryResponse(
        double average,
        long count,
        Map<Integer, Long> distribution
) {}
