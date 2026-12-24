;; 36. proxy-super takes the method out of the proxy while it runs and puts the old map back (core_proxy.clj:389-394). With two threads
;;     the "old map" may be one without the method: the proxy's own code is then gone from that object for good.
(println (clojure-version))
(dotimes [_ 3]
  (let [ran (atom 0) l (proxy [java.util.Vector] [] (add [x] (when (neg? x) (throw (IllegalArgumentException. "negative"))) (swap! ran inc) (proxy-super add x)))]
    (run! deref (mapv (fn [_] (future (dotimes [i 10000] (.add ^java.util.Vector l i)))) (range 4)))
    (print "40,000 calls from 4 threads ran the proxy's code" @ran "times.")
    (reset! ran 0) (dotimes [i 10] (try (.add ^java.util.Vector l -1) (catch IllegalArgumentException _)))
    (println "   Afterwards, one thread adds -1 ten times, which the proxy forbids:" (count (filter neg? l)) "were added")))
(shutdown-agents)
