export default {
  esbuild: { jsx: 'automatic' },
  server: { port: 5173, proxy: {
    '/api': 'http://localhost:8080',       // platform-api
    '/comptes': 'http://localhost:8081',   // paiement-service
    '/chambres': 'http://localhost:8082',  // hotel-service
    '/vols': 'http://localhost:8083'       // vol-service
  } }
};
