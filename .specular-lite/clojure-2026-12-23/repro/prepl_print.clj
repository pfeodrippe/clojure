;; localhost only. A prepl session in which the user limits printing.
(require '[clojure.core.server :as s] '[clojure.edn :as edn])
(println "clojure" (clojure-version))
(let [srv (s/start-server {:name "p" :address "127.0.0.1" :port 0 :accept 'clojure.core.server/io-prepl :server-daemon true})
      c (java.net.Socket. "127.0.0.1" (.getLocalPort srv)) w (java.io.OutputStreamWriter. (.getOutputStream c)) r (java.io.BufferedReader. (java.io.InputStreamReader. (.getInputStream c)))]
  (.setSoTimeout c 3000)
  (doseq [l ["(+ 1 2)" "(set! *print-length* 3)" "(+ 1 2)" "(set! *print-length* nil)" "(set! *print-level* 1)" "{:a {:b {:c 1}}}" "(/ 1 0)" "(set! *print-level* nil)" "(set! *print-readably* false)" "\"x\"" "(do (future (println :hi)) (Thread/sleep 200) 1)"]]
    (.write w (str l "\n")) (.flush w)
    (loop [] (let [line (try (.readLine r) (catch java.net.SocketTimeoutException _ nil)) m (try (edn/read-string {:default tagged-literal} line) (catch Throwable t (str "UNREADABLE: " (ex-message t))))]
      (println l "=>" (subs (str line) 0 (min 160 (count (str line)))) (if (string? m) m ""))
      (when (and line (or (string? m) (not= :ret (:tag m)))) (when-not (string? m) (recur)))))))
(System/exit 0)
