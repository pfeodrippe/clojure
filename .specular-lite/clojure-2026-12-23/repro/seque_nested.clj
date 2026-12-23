;; No injected pauses. A seque whose source uses other seques while it is being filled (one per file, page, query ...).
(println "clojure" (clojure-version))
(defn wait [f] (let [r (deref (future (f)) 5000 :HANG)] (if (vector? r) (str (count r) " results") r)))
(defn total [page] (reduce + (seque 10 (map #(* page %) (range 5)))))     ; one page, read ahead with seque
(defn rows [page] (seque 10 (map #(+ (* 100 page) %) (range (mod page 3)))))  ; some pages are empty
(println "map of a fn that uses seque                  :" (wait #(vec (map total (range 4)))))
(println "the same, read ahead with seque              :" (wait #(vec (seque 10 (map total (range 4))))))
(println "mapcat of seques, some empty                 :" (wait #(vec (mapcat rows (range 40)))))
(println "the same, read ahead with seque              :" (wait #(vec (seque 10 (mapcat rows (range 40))))))
(doseq [[^Thread t st] (Thread/getAllStackTraces) :when (re-find #"send-off" (.getName t)) :when (some #(re-find #"seque\$drain" (str %)) st)]
  (println " stuck:" (.getName t) (str (.getState t)) (vec (map str (take 3 (filter #(re-find #"BlockingQueue|core\$seque" (str %)) st))))))
(System/exit 0)
