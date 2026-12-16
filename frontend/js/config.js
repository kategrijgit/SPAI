// Adres API backendu.
// - Aplikacja desktop i backend na localhost:8080 serwują ten frontend same: API jest pod "/api".
// - index.html otwarty z dysku albo z osobnego serwera (np. python -m http.server 5500):
//   API szukamy pod http://127.0.0.1:8080/api.
(function () {
  var servedByBackend = (location.protocol === "http:" || location.protocol === "https:")
    && location.port !== "5500";
  window.SPAI_CONFIG = {
    apiBaseUrl: servedByBackend ? "/api" : "http://127.0.0.1:8080/api"
  };
})();
