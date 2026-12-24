;; 33. A transaction that waits in ensure for a writer keeps the read locks of its earlier ensures while it waits
;;     (blockAndBail, LockingTransaction.java:161-173), so the writer it waits for waits for it: both time out after 100 ms, start again
;;     together and meet again. READER only ensures two refs, WRITER only alters them, in the other order.
(println (clojure-version))
(defn work [us] (let [e (+ (System/nanoTime) (* 1000 (long us)))] (while (< (System/nanoTime) e))))
(defn race [reader-op r-us w-us limit]
  (let [x (ref 0) y (ref 0) tries (atom [0 0]) bar (java.util.concurrent.CyclicBarrier. 2) s (System/nanoTime) stop (atom false)
        check #(when @stop (throw (Exception. "stopped by the test")))
        reader (future (.await bar) (dosync (check) (swap! tries update 0 inc) (+ (reader-op x) (do (work r-us) (reader-op y)))))
        writer (future (.await bar) (dosync (check) (swap! tries update 1 inc) (alter y inc) (work w-us) (alter x inc)))
        ok (and (not= :no (deref reader limit :no)) (not= :no (deref writer limit :no)))]
    (reset! stop true)
    (str (if ok "both done after " "NOT DONE after ") (quot (- (System/nanoTime) s) 1000000) " ms, attempts " @tries)))
(doseq [[r w] [[1000 1000] [20000 10000] [60000 20000]]]
  (println "reader needs" r "us between its two refs, writer" w "us")
  (println "   ensure, ensure             :" (race ensure r w 25000))
  (println "   the same with alter identity:" (race #(alter % identity) r w 25000)))
(shutdown-agents)
