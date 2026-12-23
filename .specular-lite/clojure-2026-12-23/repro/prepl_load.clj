;; localhost only. Output from many threads and taps into one prepl: every line must be a readable message and nothing may be lost.
(require '[clojure.core.server :as s] '[clojure.edn :as edn])
(println "clojure" (clojure-version))
(let [srv (s/start-server {:name "p" :address "127.0.0.1" :port 0 :accept 'clojure.core.server/io-prepl})
      c (java.net.Socket. "127.0.0.1" (.getLocalPort srv)) w (java.io.OutputStreamWriter. (.getOutputStream c)) rd (java.io.BufferedReader. (java.io.InputStreamReader. (.getInputStream c)))]
  (.setSoTimeout c 20000)
  (.write w "(do (run! deref (doall (for [t (range 4)] (future (dotimes [i 3000] (println (str \"<\" t \":\" i \">\")) (when (zero? (mod i 10)) (tap> [t i]) (Thread/yield))))))) (Thread/sleep 1000) (flush) :done)\n") (.flush w)
  (loop [out (StringBuilder.) taps 0 bad 0]
    (let [l (try (.readLine rd) (catch java.net.SocketTimeoutException _ nil)) m (try (edn/read-string l) (catch Throwable _ :bad))]
      (cond (nil? l) (println "timeout") (= m :bad) (recur out taps (inc bad))
            (= :out (:tag m)) (recur (.append out ^String (:val m)) taps bad) (= :tap (:tag m)) (recur out (inc taps) bad)
            (= :ret (:tag m)) (let [toks (re-seq #"<\d:\d+>" (str out))] (println "ret" (:val m) "| unreadable lines" bad "| printed tokens" (count toks) "distinct" (count (set toks)) "of 12000 | taps" taps "of 1200"))
            :else (recur out taps bad)))))
(System/exit 0)
