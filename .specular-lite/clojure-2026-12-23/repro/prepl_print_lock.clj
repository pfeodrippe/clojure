;; 30. io-prepl prints the returned value while it holds the lock that every printed line needs (server.clj:289-300).
;;     A lazy result whose elements are computed by other threads that print hangs the session for ever.
(require '[clojure.core.server :as s])
(println (clojure-version))
(def srv (s/start-server {:name "p30" :port 0 :address "127.0.0.1" :accept 'clojure.core.server/io-prepl}))
(defn session [forms]
  (with-open [k (java.net.Socket. "127.0.0.1" (.getLocalPort ^java.net.ServerSocket srv))]
    (.setSoTimeout k 5000)
    (let [w (java.io.OutputStreamWriter. (.getOutputStream k)) r (java.io.BufferedReader. (java.io.InputStreamReader. (.getInputStream k)))]
      (.write w (str forms "\n")) (.flush w)
      (loop [] (when-let [l (try (.readLine r) (catch java.net.SocketTimeoutException _ (println "   no answer for 5 s: HANG") nil))]
                 (println "  " l) (when-not (re-find #":val \":end\"" l) (recur)))))))
(doseq [f ["(doall (pmap (fn [x] (Thread/sleep (* 50 x)) (println \"item\" x) x) (range 20))) :end"
           "(map (fn [x] (println \"item\" x) x) (list 1 2 3)) :end"
           "(pmap (fn [x] (Thread/sleep (* 50 x)) (println \"item\" x) x) (range 20)) :end"]]
  (println f) (session f))
(println "taps of the whole program after that:"
  (let [got (atom 0)] (dotimes [_ 3] (tap> :x)) (Thread/sleep 300) (add-tap (fn [_] (swap! got inc))) (dotimes [_ 3] (tap> :x)) (Thread/sleep 1000) (str @got " of 3 delivered")))
(let [st (Thread/getAllStackTraces)]
  (doseq [[^Thread t tr] st :when (some #(re-find #"io_prepl" (.getClassName ^StackTraceElement %)) tr)]
    (println (.getName t) (.getState t) "|" (first tr)) ))
(System/exit 0)
