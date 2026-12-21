// Keep the original text for single addresses and legacy free-form entries.
export function ipList(input: string) {
  const single = { count: 1, at: () => input }
  const [address, ...suffixes] = input.split('/')
  const parts = address.split('.')
  if (!suffixes.length || parts.length !== 4 ||
      [...parts, ...suffixes].some(part => !/^\d{1,3}$/.test(part) || Number(part) > 255)) return single

  const prefix = Number(suffixes[0])
  if (suffixes.length > 1 || prefix > 32) {
    const base = address.slice(0, address.lastIndexOf('.') + 1)
    const addresses = [address, ...suffixes.map(last => base + last)]
    return { count: addresses.length, at: (index: number) => addresses[index] }
  }

  // Compute only the requested address, even for a /0.
  const size = 2 ** (32 - prefix)
  const numeric = parts.reduce((value, part) => value * 256 + Number(part), 0)
  const network = Math.floor(numeric / size) * size
  // /31 and /32 have no reserved network or broadcast addresses.
  const reserved = prefix < 31 ? 1 : 0
  return {
    count: size - 2 * reserved,
    at: (index: number) => [24, 16, 8, 0].map(shift => ((network + reserved + index) >>> shift) & 255).join('.'),
  }
}
