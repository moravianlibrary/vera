// DEC-0024: UUIDv7 ids for the contract and mock.
let lastTimestamp = -1;
let randA = 0;
let randB = 0n;

function randomBits(): Uint8Array {
  return crypto.getRandomValues(new Uint8Array(10));
}

export function newId(now: number = Date.now()): string {
  let timestamp = Math.max(Math.floor(now), lastTimestamp);
  if (timestamp === lastTimestamp) {
    randA++;
    if (randA > 0xfff) {
      timestamp++;
      randA = 0;
    }
  } else {
    const bytes = randomBits();
    randA = ((bytes[0] & 0x0f) << 8) | bytes[1];
    randB = 0n;
    for (let index = 2; index < bytes.length; index++) randB = (randB << 8n) | BigInt(bytes[index]);
    randB &= (1n << 62n) - 1n;
  }
  lastTimestamp = timestamp;

  const time = timestamp.toString(16).padStart(12, "0");
  const a = randA.toString(16).padStart(3, "0");
  const variantAndB = (0x8000000000000000n | randB).toString(16).padStart(16, "0");
  return `${time.slice(0, 8)}-${time.slice(8)}-7${a}-${variantAndB.slice(0, 4)}-${variantAndB.slice(4)}`;
}
