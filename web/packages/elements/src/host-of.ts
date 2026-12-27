/** The host an address is on, or `undefined` for one of Armature's own (`/demo`) or one that is not finished yet. */
export function hostOf(address: string): string | undefined {
  try {
    const { protocol, hostname } = new URL(address.trim());
    return /^https?:$/.test(protocol) && hostname.includes(".") ? hostname : undefined;
  } catch {
    return undefined;
  }
}
