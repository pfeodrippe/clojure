;; for and doseq with random :when, :while, :let and nested bindings, compiled, against a plain interpreter; sources chunked and not.  for_model.clj SEED ROUNDS
(println (clojure-version))
(def ^java.util.Random rnd (java.util.Random. (parse-long (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt rnd (int n)))
(def ^:dynamic *log* nil)
(defn t! [x] (swap! *log* conj x) x)
(def syms '[a b c d e f g h])
(defn ex [vars] (let [v #(if (and (seq vars) (< (ri 4) 3)) (nth vars (ri (count vars))) (ri 5))] (case (int (ri 4)) 0 (v) 1 (list '+ (v) (v)) 2 (list '- (v) (v)) 3 (list '* (v) 2))))
(defn tst [vars] (let [e (ex vars)] (case (int (ri 4)) 0 (list 'odd? e) 1 (list '< e (ri 8)) 2 (list 'not= (ri 4) e) 3 (list 'pos? e))))
(defn src [vars] (case (int (ri 7)) 0 (list 'range (list 'min 40 (list 'abs (ex vars)))) 1 (list 'vec (list 'range (ri 40))) 2 (list 'list (ex vars) (ex vars) 3) 3 (list 'map 'inc (list 'range (ri 5))) 4 nil 5 (list 'filter 'odd? (list 'range (ri 9))) 6 (list 'take (ri 40) (list 'iterate 'inc (ex vars)))))
(defn clauses [] (loop [cs [] vars [] n (inc (ri 3)) i 0]
  (if (zero? n) cs
    (let [s (if (and (seq vars) (zero? (ri 5))) (nth vars (ri (count vars))) (syms i)) cs (conj cs s (src vars)) vars (vec (distinct (conj vars s)))
          [cs vars] (loop [cs cs vars vars k (ri 4) j 0] (if (zero? k) [cs vars] (case (int (ri 3)) 0 (recur (conj cs :when (list 't! (tst vars))) vars (dec k) j) 1 (recur (conj cs :while (list 't! (tst vars))) vars (dec k) j) 2 (let [s (symbol (str "l" i j))] (recur (conj cs :let [s (list 't! (ex vars))]) (conj vars s) (dec k) (inc j))))))]
      (recur cs vars (dec n) (inc i))))))
(def fs {'+ + '- - '* * 'odd? odd? '< < 'not= not= 'pos? pos? 'range range 'min min 'abs abs 'vec vec 'list list 'map map 'inc inc 'filter filter 'take take 'iterate iterate 't! #'t!})
(defn ev [e env] (cond (symbol? e) (if (contains? env e) (env e) (fs e)) (seq? e) (apply (ev (first e) env) (map #(ev % env) (rest e))) :else e))
;; :stop from a :while ends the loop of the nearest binding
(defn interp [cs env emit] (if (empty? cs) (do (emit env) :go)
  (let [[k v & more] cs] (case k :when (if (ev v env) (interp more env emit) :go) :while (if (ev v env) (interp more env emit) :stop) :let (interp more (assoc env (v 0) (ev (v 1) env)) emit)
     (do (loop [s (seq (ev v env))] (when s (when (not= :stop (interp more (assoc env k (first s)) emit)) (recur (next s))))) :go)))))
(let [bad (atom nil) c (atom 0) n (parse-long (or (second *command-line-args*) "4000")) cap (fn [f] (binding [*log* (atom [])] (let [r (try (f) (catch Throwable t [:ex (class t) (ex-message t)]))] [r @*log*])))]
  (dotimes [_ n]
    (let [cs (clauses) vars (filterv #(some #{%} (concat syms '[l00 l01 l02 l10 l11 l12 l20 l21 l22])) (distinct (filter symbol? (mapcat #(cond (vector? %) [(first %)] (symbol? %) [%]) (map (fn [[k v]] (if (= k :let) v k)) (partition 2 cs))))))
          want (cap #(let [o (atom [])] (interp cs {} (fn [env] (swap! o conj (mapv env vars)))) @o))
          f (cap (eval `(fn [] (vec (for ~cs ~vars))))) d (cap (eval `(fn [] (let [o# (atom [])] (doseq ~cs (swap! o# conj ~vars)) @o#))))]
      (doseq [[k got] [[:doseq d] [:for [(f 0) (want 1)]]]] (when (not= got want) (swap! c inc) (when (or (nil? @bad) (< (count (pr-str cs)) (count (pr-str (second @bad))))) (reset! bad [k cs got want]))))))
  (println n "forms; different:" @c) (when @bad (prn @bad)))
