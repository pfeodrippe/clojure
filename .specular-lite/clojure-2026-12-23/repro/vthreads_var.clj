;; 43. alter-var-root on virtual threads (JDK 21 to 23): as many calls as there are processors, and every virtual thread stands still
(println (clojure-version) "java" (System/getProperty "java.version") "processors" (.availableProcessors (Runtime/getRuntime)))
(def cache {})
(def cache-atom (atom {}))
(defmacro vt [& body] `(Thread/startVirtualThread (fn [] ~@body)))
(defn run [update!]
  (let [n (.availableProcessors (Runtime/getRuntime))
        config (delay (Thread/sleep 300) :config)                 ; e.g. read over the network
        started (promise) done (java.util.concurrent.CountDownLatch. (inc n))]
    (vt (deliver started true) @config (.countDown done))          ; computes config; gives up its processor while it waits
    @started (Thread/sleep 50)
    (dotimes [i n] (vt (update! i (fn [m] (assoc m i @config))) (.countDown done)))
    (if (.await done 5 java.util.concurrent.TimeUnit/SECONDS) :finished
      (let [p (promise)] (vt (deliver p :ran)) [:HANGS :another-virtual-thread (deref p 2000 :NEVER-RUNS)]))))
(println "swap!          " (run (fn [_ f] (swap! cache-atom f))))
(println "alter-var-root " (run (fn [_ f] (alter-var-root #'cache f))))
(System/exit 0)
