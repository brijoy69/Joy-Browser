package com.example.vpn

/**
 * VPN-Ready Architecture (Section 9):
 * Separates full-device VPN tunnel abstraction (WireGuard / Android VpnService) from DNS-over-HTTPS.
 * Current release focuses on encrypted DNS-over-HTTPS via LocalDohProxy without mislabeling DNS as a VPN.
 */
enum class VpnProtocol {
  WIREGUARD,
}

sealed interface VpnTunnelState {
  data object NotConfigured : VpnTunnelState
  data object Disconnected : VpnTunnelState
  data class Connecting(val protocol: VpnProtocol) : VpnTunnelState
  data class Connected(val endpointName: String, val protocol: VpnProtocol) : VpnTunnelState
}

interface VpnTunnelController {
  val state: VpnTunnelState
  fun supportsFullDeviceTunnel(): Boolean
}

class StubVpnArchitectureController : VpnTunnelController {
  override val state: VpnTunnelState = VpnTunnelState.NotConfigured
  override fun supportsFullDeviceTunnel(): Boolean = false
}
