;; 32. commute (and any commit) that meets a running writer retries without waiting: 10,000 retries are used up in a
;;     few ms and the transaction throws "Transaction failed after reaching retry limit" (LockingTransaction.java:293-296)
(println (clojure-version))
(defn attempt [f] (let [s (System/nanoTime) r (try (f) :ok (catch Throwable t (str (.getSimpleName (class t)) ": " (.getMessage t))))] [r (quot (- (System/nanoTime) s) 1000000) :ms]))
(defn against-writer [op ms]
  (let [r (ref 0) p (promise) tries (atom 0)
        long-tx (future (dosync (alter r inc) (deliver p 1) (Thread/sleep (long ms))))
        _ @p res (attempt #(dosync (swap! tries inc) (op r)))]
    @long-tx (println "   " res "attempts" @tries "final value" @r)))
(doseq [ms [5 20 100 500]]
  (println "another transaction has altered the ref and runs for" ms "ms")
  (print "  commute") (against-writer #(commute % inc) ms) (print "  alter  ") (against-writer #(alter % inc) ms))
(println "two threads, no sleep, 3 s of: A (dosync (alter a inc) (commute b inc))   B (dosync (commute a inc) (alter b inc))")
(let [a (ref 0) b (ref 0) errs (atom {}) end (+ (System/nanoTime) 3000000000)
      go (fn [f] (future (loop [c 0] (if (< (System/nanoTime) end)
                                       (recur (+ c (try (f) 1 (catch Throwable t (swap! errs update (.getMessage t) (fnil inc 0)) 0)))) c))))
      n (mapv deref [(go #(dosync (alter a inc) (commute b inc))) (go #(dosync (commute a inc) (alter b inc)))])]
  (println "    committed" (reduce + n) "final values" @a @b "thrown" @errs))
(shutdown-agents)
