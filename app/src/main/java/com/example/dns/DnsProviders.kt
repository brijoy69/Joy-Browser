package com.example.dns

data class DnsProviderPreset(
  val id: String,
  val name: String,
  val primaryIp: String,
  val secondaryIp: String,
  val dohUrl: String,
  val bootstrapIps: List<String>,
  val description: String,
)

object DnsProviders {
  val Automatic =
    DnsProviderPreset(
      id = "automatic",
      name = "Automatic",
      primaryIp = "System DNS",
      secondaryIp = "System DNS",
      dohUrl = "",
      bootstrapIps = emptyList(),
      description = "Uses your Android network's default DNS resolver.",
    )

  val Cloudflare =
    DnsProviderPreset(
      id = "cloudflare",
      name = "Cloudflare",
      primaryIp = "1.1.1.1",
      secondaryIp = "1.0.0.1",
      dohUrl = "https://cloudflare-dns.com/dns-query",
      bootstrapIps = listOf("1.1.1.1", "1.0.0.1"),
      description = "Fast privacy-first DNS-over-HTTPS resolver.",
    )

  val Google =
    DnsProviderPreset(
      id = "google",
      name = "Google",
      primaryIp = "8.8.8.8",
      secondaryIp = "8.8.4.4",
      dohUrl = "https://dns.google/dns-query",
      bootstrapIps = listOf("8.8.8.8", "8.8.4.4"),
      description = "High-availability global DNS-over-HTTPS.",
    )

  val Quad9 =
    DnsProviderPreset(
      id = "quad9",
      name = "Quad9",
      primaryIp = "9.9.9.9",
      secondaryIp = "149.112.112.112",
      dohUrl = "https://dns.quad9.net/dns-query",
      bootstrapIps = listOf("9.9.9.9", "149.112.112.112"),
      description = "Security-focused DoH blocking known malicious domains.",
    )

  val AdGuard =
    DnsProviderPreset(
      id = "adguard",
      name = "AdGuard",
      primaryIp = "94.140.14.14",
      secondaryIp = "94.140.15.15",
      dohUrl = "https://dns.adguard-dns.com/dns-query",
      bootstrapIps = listOf("94.140.14.14", "94.140.15.15"),
      description = "Ad & tracker filtering DNS-over-HTTPS.",
    )

  val OpenDns =
    DnsProviderPreset(
      id = "opendns",
      name = "OpenDNS",
      primaryIp = "208.67.222.222",
      secondaryIp = "208.67.220.220",
      dohUrl = "https://doh.opendns.com/dns-query",
      bootstrapIps = listOf("208.67.222.222", "208.67.220.220"),
      description = "Cisco-backed reliable DNS-over-HTTPS.",
    )

  val Custom =
    DnsProviderPreset(
      id = "custom",
      name = "Custom DoH",
      primaryIp = "Custom Endpoint",
      secondaryIp = "HTTPS RFC 8484",
      dohUrl = "",
      bootstrapIps = emptyList(),
      description = "Use your own RFC 8484 DNS-over-HTTPS URL.",
    )

  val presets: List<DnsProviderPreset> =
    listOf(Cloudflare, Google, Quad9, AdGuard, OpenDns, Automatic, Custom)

  fun findById(id: String): DnsProviderPreset = presets.firstOrNull { it.id == id } ?: Cloudflare
}
