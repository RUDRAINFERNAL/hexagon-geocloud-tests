package com.hexagon.geocloud;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class Config {
    public static final String GRAPHQL_ENDPOINT = "https://uat-hxdr.com/graphql";
    public static final String GROUPED_ASSET_ID = "8cfba4a4-ab33-4d24-860e-a00ae42c8154";
    public static final String SHARING_CODE = "28ec6378-8f43-4013-9cd7-c7c0ef6cf9f3";
    public static final String EXPECTED_SHARING_CODE_EXPIRY = System.getProperty(
            "geocloud.expectedSharingCodeExpiry",
            System.getenv().getOrDefault(
                    "GEOCLOUD_EXPECTED_SHARING_CODE_EXPIRY",
                    "2027-03-31T16:04:30.836Z"));
    private static final String SHARED_ASSET_URL =
            "https://geocloud.uat-hxdr.com/shared-asset/" + GROUPED_ASSET_ID;

    private Config() {}

    public static String sharedAssetUrl(String measurementUnit) {
        return SHARED_ASSET_URL
                + "?code=" + URLEncoder.encode(SHARING_CODE, StandardCharsets.UTF_8)
                + "&measurementUnit=" + URLEncoder.encode(measurementUnit, StandardCharsets.UTF_8)
                + "&previewTypes=POINT_CLOUD";
    }
}
