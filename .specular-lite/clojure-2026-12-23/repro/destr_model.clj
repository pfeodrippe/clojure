;; The new map directives of 1.13 (:select :all :excess :missing, :keys!, & and :req!) against an independent model.
;; Patterns use each key once; nested patterns meet maps or nil (what the directives document).
(def ^java.util.Random r (java.util.Random. (Long/parseLong (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt r n))
(defn pick [xs] (nth xs (ri (count xs))))
(defn shuf [xs] (let [a (java.util.ArrayList. ^java.util.Collection xs)] (java.util.Collections/shuffle a r) (vec a)))
(def cnt (atom 0))
(defn sym [] (symbol (str "v" (swap! cnt inc))))
;; pattern description: {:es [{:k :kind(:keys :and :keys! :and! :bind :req!) :local :sub}] :or {k default}}
(defn gen [d]
  (let [ks (take (inc (ri 5)) (shuf [:a :b :c :d :e :n/a :n/f "s"]))
        es (vec (for [k ks]
             (let [kind (get [:keys :keys :and :keys! :and! :bind :req!] (ri 7))
                   kind (if (string? k) (if (#{:keys! :and! :req!} kind) :req! :bind) kind)
                   sub (when (and (pos? d) (#{:bind :req!} kind) (< (ri 3) 2)) (gen (dec d)))]
               {:k k :kind kind :local (if (#{:keys :keys!} kind) (symbol (name k)) (sym)) :sub sub})))
        ;; :keys with same local name twice (:a, :n/a): drop the second
        es (vals (reduce (fn [m e] (if (m (:local e)) m (assoc m (:local e) e))) (array-map) es))
        ors (into {} (for [e es :when (and (#{:keys :and :bind} (:kind e)) (< (ri 3) 1))]
                       [(:k e) (if (:sub e) {:zz 100} (pick [1 false :dflt]))]))]
    {:es es :or ors}))
(defn form [p dirs]
  (let [by (group-by :kind (:es p))
        kf #(symbol (namespace %) (name %))
        amp (fn [ks as] (vec (concat (map (comp kf :k) ks) (when (seq as) (cons '& (map :k as))))))
        dest (fn [e] (if (:sub e) (assoc (form (:sub e) nil) :as (sym)) (:local e)))]
    (cond-> (into {} (map (juxt dest :k)) (:bind by))
      (seq (concat (:keys by) (:and by))) (assoc :keys (amp (:keys by) (:and by)))
      (seq (concat (:keys! by) (:and! by))) (assoc :keys! (amp (:keys! by) (:and! by)))
      (seq (:req! by)) (assoc :req! (into {} (map (juxt dest :k)) (:req! by)))
      (seq (:or p)) (assoc :or (into {} (for [[k v] (:or p)] [(let [e (first (filter #(= k (:k %)) (:es p)))] (if (and (nil? (:sub e)) (#{:keys :bind} (:kind e)) (< (ri 2) 1)) (:local e) k)) v])))
      dirs (merge dirs))))
(defn gval [p] ;; a value for the pattern: map (or nil) with a random part of the keys and extra ones
  (when (< (ri 8) 7)
    (into {} (concat (for [e (:es p) :when (< (ri 4) 3)] [(:k e) (if (:sub e) (gval (:sub e)) (pick [1 2 nil false]))])
                     (when (< (ri 2) 1) [[:extra (ri 5)]])))))
(def req? #{:keys! :and! :req!})
(defn at [p m e] (get m (:k e) (get (:or p) (:k e))))
(defn sel [p m]
  (let [subs (into {} (for [e (:es p) :when (:sub e) :let [s (sel (:sub e) (at p m e))] :when (some? s)] [(:k e) s]))]
    (when (or (some? m) (seq (:or p)) (seq subs))
      (into {} (for [e (:es p) :let [k (:k e)] :when (or (contains? m k) (contains? (:or p) k) (contains? subs k))]
                 [k (get subs k (at p m e))])))))
(defn all [p m]
  (let [subs (into {} (for [e (:es p) :when (:sub e) :let [s (all (:sub e) (at p m e))] :when (some? s)] [(:k e) s]))]
    (when (or (some? m) (seq (:or p)) (seq subs)) (into {} (concat (:or p) m subs)))))
(defn exc [p m]
  (let [ks (set (map :k (:es p)))]
    (not-empty (into {} (concat (remove (comp ks key) m)
      (for [e (:es p) :when (:sub e) :let [s (exc (:sub e) (at p m e))] :when s] [(:k e) s]))))))
(defn mis [p m]
  (not-empty (into {} (concat (for [e (:es p) :when (and (req? (:kind e)) (not (contains? m (:k e))))] [(:k e) nil])
    (for [e (:es p) :when (:sub e) :let [s (mis (:sub e) (at p m e))] :when s] [(:k e) s])))))
(defn locals [p m] (into {} (mapcat (fn [e] (cond (:sub e) (locals (:sub e) (at p m e)) (#{:and :and!} (:kind e)) nil :else [[(:local e) (at p m e)]])) (:es p))))
(defn all-locals [p] (mapcat (fn [e] (cond (:sub e) (all-locals (:sub e)) (#{:and :and!} (:kind e)) nil :else [(:local e)])) (:es p)))
(def bad (atom 0))
(dotimes [i 6000]
  (let [p (gen 2) m (gval p) f (form p '{:select SEL :all ALL :excess EXC :missing MIS}) ls (all-locals p) dup? (not= (count ls) (count (set ls)))
        code (list 'let [f (list 'quote m)] {:select 'SEL :all 'ALL :excess 'EXC :missing 'MIS :locals (when-not dup? (into {} (map (fn [l] [(list 'quote l) l])) ls))})
        got (try (eval code) (catch Throwable e {:error (str (or (ex-cause e) e))}))
        want {:select (sel p m) :all (all p m) :excess (exc p m) :missing (mis p m) :locals (when-not dup? (locals p m))}
        ;; without :missing a missing required key must throw, and must not when nothing is missing
        thr (try (eval (list 'let [(form p nil) (list 'quote m)] :ok)) (catch IllegalArgumentException e :missing) (catch Throwable e (str e)))]
    (when (or (not= got want) (not= thr (if (mis p m) :missing :ok)))
      (when (< (swap! bad inc) 6) (println "DIFFERENT" (pr-str code)) (println "  got " (pr-str (into {} (filter (fn [[k v]] (not= v (want k))) got)) thr)) (println "  want" (pr-str (into {} (filter (fn [[k v]] (not= v (got k))) want))))))))
(println "6000 random patterns," @bad "differ from the model")
