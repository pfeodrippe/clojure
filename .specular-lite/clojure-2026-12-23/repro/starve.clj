;; which small transactions need very long together? one transaction per thread, random operations, random work between them
(println (clojure-version))
(let [[seed secs kinds] *command-line-args* seed (parse-long seed) secs (parse-long secs) kinds (read-string kinds)
      rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %))) end (+ (System/nanoTime) (* secs 1000000000)) worst (atom []) n (atom 0)]
  (while (< (System/nanoTime) end)
    (let [threads (+ 2 (ri 2)) refs (vec (repeatedly 3 #(ref 0))) unit (pick [0 1 5 10])
          progs (vec (repeatedly threads (fn [] (loop [ops [] i (inc (ri 3)) cm #{}] (if (zero? i) ops (let [k (pick kinds) r (ri 3) k (if (and (= k :alter) (cm r)) :commute k)] (recur (conj ops [k r (* unit (ri 4))]) (dec i) (if (= k :commute) (conj cm r) cm))))))))
          tries (atom (vec (repeat threads 0))) stop (atom false) bar (java.util.concurrent.CyclicBarrier. threads) t0 (System/nanoTime)
          fs (mapv (fn [t] (future (.await bar) (try (dosync (when @stop (throw (Exception. "stopped"))) (swap! tries update t inc)
                                                  (doseq [[k r w] (progs t)] (let [x (refs r)] (case k :deref @x :alter (alter x inc) :commute (commute x inc) :ensure (ensure x))) (when (pos? w) (Thread/sleep (long w)))))
                                                  :ok (catch Throwable e (ex-message e))))) (range threads))
          rs (mapv #(deref % 4000 :LONG) fs) ms (quot (- (System/nanoTime) t0) 1000000) work (reduce + (map last (mapcat identity progs)))]
      (reset! stop true) (run! deref fs) (swap! n inc)
      (when (or (some string? rs) (> ms (+ 250 (* 5 work)))) (swap! worst conj [ms work @tries rs progs]))))
  (println @n "groups, slow or failed:" (count @worst))
  (doseq [w (take 8 (sort-by (comp - first) @worst))] (println w)))
(shutdown-agents)
