;; no failure seen: many threads make the same keywords from strings and drop them while the GC clears the table; two live instances of one keyword?
;; kw_identity.clj SECONDS NAMES
(println (clojure-version) (System/getProperty "java.version") (mapv #(.getName ^java.lang.management.GarbageCollectorMXBean %) (java.lang.management.ManagementFactory/getGarbageCollectorMXBeans)))
(set! *unchecked-math* true)
(let [[secs names] (map parse-long *command-line-args*) secs (or secs 20) names (long (or names 200)) end (+ (System/nanoTime) (* secs 1000000000)) bad (atom 0) n (atom 0) nth* 3
      ^java.util.concurrent.atomic.AtomicReferenceArray slots (java.util.concurrent.atomic.AtomicReferenceArray. (int names)) strs (object-array (map #(str "kw-" %) (range names)))]
  (doseq [f (doall (for [t (range nth*)]
              (future (let [r (java.util.concurrent.ThreadLocalRandom/current)]
                (while (< (System/nanoTime) end)
                  (dotimes [_ 2000]
                    (let [i (.nextInt r names) k (keyword (aget ^objects strs i)) o (.get slots i)]
                      ;; o was put there by some thread and is alive now; k is alive too: they must be the same object
                      (when (and o (not (identical? o k))) (when (< (swap! bad inc) 5) (println "TWO" k (System/identityHashCode k) (System/identityHashCode o) "=" (= k o))))
                      (if (zero? (.nextInt r 3)) (.set slots i nil) (.set slots i k))))
                  (swap! n + 2000))))))] @f)
  (println "looked up" @n "wrong" @bad))
(shutdown-agents)
