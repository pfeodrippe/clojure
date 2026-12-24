(def req-lock (Object.))(println (clojure-version) (first *command-line-args*))
(def res (for [i (range 100)]
  (let [req (if (= "serial" (first *command-line-args*)) (fn [ns] (locking req-lock (require ns))) require)
        r (mapv deref (mapv (fn [n] (future (try (req (symbol (str "g" i "." n))) :ok (catch Throwable t (let [s (str (ex-message (or (ex-cause t) t)))] (subs s 0 (min 30 (count s)))))))) ["a" "b" "c" "d"]))
        e (fn [f] (try (eval f) :ok (catch Throwable t (.getSimpleName (class (or (ex-cause t) t))))))
        s (fn [n] (symbol (str "g" i ".base") n))]
    [r (mapv #(e (list (s "p") %)) ["s" 1 :k ''s]) (mapv #(e (list (s "m") {:k %})) [:a :b :c :d]) (count (eval `(deref ~(s "state"))))])))
(doseq [[k v] (sort-by (comp - val) (frequencies res))] (println v k))
(shutdown-agents)
