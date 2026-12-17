// Read-only smoke benchmark. Run with the Compose application already started.
const base = process.env.BASE_URL || 'http://localhost:8080';
const requests = Number(process.env.LOAD_REQUESTS || 100);
const concurrency = Number(process.env.LOAD_CONCURRENCY || 8);
const limit = Number(process.env.P95_LIMIT_MS || 1000);
if (![requests, concurrency, limit].every(n => Number.isInteger(n) && n > 0)) {
  throw new Error('LOAD_REQUESTS, LOAD_CONCURRENCY, and P95_LIMIT_MS must be positive integers');
}
const pickup = new Date(Date.now() + 10 * 86400000).toISOString();
const path = `/api/v1/fleet?${new URLSearchParams({ branchId: '11111111-1111-1111-1111-111111111111', startsAt: pickup, days: '3' })}`;
let issued = 0;
let errors = 0;
const timings = [];
const started = performance.now();
await Promise.all(Array.from({ length: Math.min(concurrency, requests) }, async () => {
  while (issued++ < requests) {
    const before = performance.now();
    try {
      const response = await fetch(base + path, { signal: AbortSignal.timeout(10000) });
      if (!response.ok) errors++;
      await response.arrayBuffer();
    } catch { errors++; }
    timings.push(performance.now() - before);
  }
}));
timings.sort((a, b) => a - b);
const elapsed = performance.now() - started;
const p95 = timings[Math.ceil(timings.length * .95) - 1];
console.log(JSON.stringify({ requests: timings.length, concurrency, errors, p50Ms: +timings[Math.ceil(timings.length * .5) - 1].toFixed(2),
  p95Ms: +p95.toFixed(2), requestsPerSecond: +(timings.length * 1000 / elapsed).toFixed(2), targetP95Ms: limit }, null, 2));
process.exitCode = errors || p95 > limit ? 1 : 0;
