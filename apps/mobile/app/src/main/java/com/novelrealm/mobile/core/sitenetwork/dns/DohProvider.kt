/*
 * Copyright 2015 Javier Tomás
 * Copyright 2024 Mihon Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Ported from Mihon (https://github.com/mihonapp/mihon) at commit 6770b88:
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/DohProviders.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.dns

import java.net.InetAddress
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps

/**
 * Mihon's DNS over HTTPS providers, after OkHttp's own sample: each resolves through its server, which it reaches by
 * the addresses written here rather than by the DNS it replaces. [id] is the value Mihon stores for the choice; the
 * names are brands, the same in every language.
 */
enum class DohProvider(val id: Int, val label: String, val url: String, val bootstrap: List<String>) {
    CLOUDFLARE(id = 1, "Cloudflare", "https://cloudflare-dns.com/dns-query", listOf(
        "162.159.36.1", "162.159.46.1", "1.1.1.1", "1.0.0.1", "162.159.132.53", "2606:4700:4700::1111",
        "2606:4700:4700::1001", "2606:4700:4700::0064", "2606:4700:4700::6400",
    )),
    GOOGLE(id = 2, "Google", "https://dns.google/dns-query", listOf(
        "8.8.4.4", "8.8.8.8", "2001:4860:4860::8888", "2001:4860:4860::8844",
    )),
    // AdGuard's "Default" works too, but "Unfiltered" makes sure no site is blocked.
    ADGUARD(id = 3, "AdGuard", "https://dns-unfiltered.adguard.com/dns-query", listOf(
        "94.140.14.140", "94.140.14.141", "2a10:50c0::1:ff", "2a10:50c0::2:ff",
    )),
    QUAD9(id = 4, "Quad9", "https://dns.quad9.net/dns-query", listOf(
        "9.9.9.9", "149.112.112.112", "2620:fe::fe", "2620:fe::9",
    )),
    ALIDNS(id = 5, "AliDNS", "https://dns.alidns.com/dns-query", listOf(
        "223.5.5.5", "223.6.6.6", "2400:3200::1", "2400:3200:baba::1",
    )),
    DNSPOD(id = 6, "DNSPod", "https://doh.pub/dns-query", listOf("1.12.12.12", "120.53.53.53")),
    DNS360(id = 7, "360", "https://doh.360.cn/dns-query", listOf(
        "101.226.4.6", "218.30.118.6", "123.125.81.6", "140.207.198.6", "180.163.249.75", "101.199.113.208",
        "36.99.170.86",
    )),
    QUAD101(id = 8, "Quad 101", "https://dns.twnic.tw/dns-query", listOf(
        "101.101.101.101", "2001:de4::101", "2001:de4::102",
    )),
    MULLVAD(id = 9, "Mullvad", "https://dns.mullvad.net/dns-query", listOf("194.242.2.2", "2a07:e340::2")),
    CONTROLD(id = 10, "Control D", "https://freedns.controld.com/p0", listOf(
        "76.76.2.0", "76.76.10.0", "2606:1a40::", "2606:1a40:1::",
    )),
    NJALLA(id = 11, "Njalla", "https://dns.njal.la/dns-query", listOf("95.215.19.53", "2001:67c:2354:2::53")),
    SHECAN(id = 12, "Shecan", "https://free.shecan.ir/dns-query", listOf("178.22.122.100", "185.51.200.2")),
    ;

    companion object {
        /** The provider stored as [id], none for Mihon's -1 or an id the app no longer knows. */
        fun fromId(id: Int): DohProvider? = entries.firstOrNull { it.id == id }
    }
}

/** Resolves the names of the client's requests through [provider], over a copy of the client built so far. */
fun OkHttpClient.Builder.dnsOverHttps(provider: DohProvider): OkHttpClient.Builder = dns(
    DnsOverHttps.Builder().client(build())
        .url(provider.url.toHttpUrl())
        .bootstrapDnsHosts(provider.bootstrap.map(InetAddress::getByName))
        .build(),
)
