;; No injected pauses. Two transactions, each commutes one ref with a function that reads the other ref.
(println "clojure" (clojure-version))
(import '[java.lang.management ManagementFactory])
(let [a (ref 1) b (ref 1) progress (java.util.concurrent.atomic.AtomicLongArray. 2)
      work (fn [i x y] (doto (Thread. #(dotimes [_ 10000000] (dosync (commute x (fn [v] (mod (+ v @y) 1000)))) (.incrementAndGet progress i)) (str "worker-" i)) (.setDaemon true) (.start)))
      ts [(work 0 a b) (work 1 b a)] t0 (System/currentTimeMillis)]
  (loop [last nil same 0]
    (Thread/sleep 1000)
    (let [now [(.get progress 0) (.get progress 1)]]
      (cond (and (= now last) (>= same 5))
            (do (println "NO PROGRESS for 5 s after" (reduce + now) "transactions, first" (- (System/currentTimeMillis) t0 6000) "ms")
                (doseq [^Thread t ts] (println (.getName t) (str (.getState t))) (doseq [e (take 9 (filter #(re-find #"clojure.lang.(Locking|Ref)|ReentrantReadWriteLock\$ReadLock|user" (str %)) (.getStackTrace t)))] (println "   " (str e))))
                (println "JVM deadlock detection:" (let [ids (.findDeadlockedThreads (ManagementFactory/getThreadMXBean))] (if ids (count ids) "nothing found")))
                (println "a third thread reading @a:" (deref (future @a) 1000 :BLOCKED)))
            (> (- (System/currentTimeMillis) t0) 60000) (println "no deadlock in 60 s, transactions" now)
            :else (recur now (if (= now last) (inc same) 0))))))
(System/exit 0)
