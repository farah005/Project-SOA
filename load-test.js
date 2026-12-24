// k6 run load-test.js   (platform and services running)
import http from 'k6/http';
import { check } from 'k6';
export const options = { vus: 10, duration: '30s', thresholds: { http_req_duration: ['p(95)<1000'] } };
export default function () {
  const r = http.get('http://localhost:8080/api/v1/offers?destination=Paris');
  check(r, { 'status 200': (x) => x.status === 200 });
}
