;; No injected pauses. seque must return the same elements as its source.
(println "clojure" (clojure-version))
(doseq [[label n len work] [["buffer 1" 1 5 0] ["buffer 2" 2 7 0] ["buffer 10" 10 25 0] ["buffer 100, slow-ish source" 100 250 200] ["default buffer 100, short source" 100 5 0]]]
  (let [rounds 20000 bad (atom 0) ex (atom nil)
        want (range len)]
    (dotimes [_ rounds]
      (let [src (map (fn [x] (dotimes [_ work] (Math/sqrt x)) x) want)
            got (vec (take (* 3 len) (seque n src)))]
        (when (not= got want) (swap! bad inc) (when-not @ex (reset! ex got)))))
    (println label "| elements" len "| wrong results" @bad "of" rounds (when @ex (str "| first wrong result ends with " (vec (take-last 12 @ex)) " length " (count @ex))))))
(shutdown-agents)
