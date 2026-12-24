(println (clojure-version))
(require '[clojure.pprint :refer [cl-format]])
(import '[java.math BigDecimal RoundingMode])
(let [rnd (java.util.Random. 5) ri #(.nextInt rnd (int %)) bad (atom {}) n (atom 0) pick #(nth % (ri (count %)))
      chk (fn [k want f & info] (swap! n inc) (let [g (try (f) (catch Throwable t (str t)))] (when-not (if (set? want) (want g) (= want g)) (swap! bad update k (fnil conj []) [info :want want :got g]))))
      group (fn [s c i] (let [neg (.startsWith ^String s "-") d (if neg (subs s 1) s)] (str (when neg "-") (apply str (reverse (apply concat (interpose [c] (partition-all i (reverse d)))))))))]
  (dotimes [_ 60000]
    (let [d (ri 6) x (case (ri 4) 0 (/ (- (ri 2000000) 1000000) 1000.0) 1 (* (.nextGaussian rnd) (Math/pow 10 (- (ri 12) 5))) 2 (double (- (ri 2000) 1000)) (/ (- (ri 20000) 10000) 100.0)) b (BigDecimal. (Double/toString x))
          s (fn [m] (.toPlainString (.setScale b (int d) ^RoundingMode m))) wants (into #{} (mapcat #(let [z (s %)] [z (if (re-find #"^-?0\.\d" z) (.replaceFirst ^String z "0\\." ".") z) (if (re-matches #"-0(\.0*)?" z) (subs z 1) z)])) [RoundingMode/HALF_UP RoundingMode/HALF_EVEN])]
      (chk :f wants #(let [r (cl-format nil (str "~," d "f") x) r (if (.endsWith ^String r ".") (subs r 0 (dec (count r))) r)] (if (re-matches #"-0(\.0*)?" r) (subs r 1) r)) x d) 
      (chk :money (into #{} (map #(.toPlainString (.setScale b 2 ^RoundingMode %))) [RoundingMode/HALF_UP RoundingMode/HALF_EVEN]) #(cl-format nil "~$" x) x)
      (when (zero? (ri 4)) (chk :f-plain (double x) #(Double/parseDouble (cl-format nil "~f" x)) x) (chk :e true #(let [v (Double/parseDouble (.replace ^String (cl-format nil "~,8e" x) "E+" "E"))] (<= (Math/abs (- v x)) (* 1e-7 (Math/abs x)))) x) (chk :g true #(let [v (Double/parseDouble (.trim ^String (cl-format nil "~,8g" x)))] (<= (Math/abs (- v x)) (* 1e-6 (Math/abs x)))) x))
      (let [w (+ 1 (ri 12))] (chk :f-width true #(let [r (cl-format nil (str "~" w "," d "f") x)] (>= (count r) w)) x w d)
        (let [i (long (* x 1000)) i (if (zero? (ri 5)) (* (bigint i) 1000000007N) i)] (chk :d (str i) #(cl-format nil "~d" i) i) (chk :dcol (group (str i) \, 3) #(cl-format nil "~:d" i) i) (chk :dpad (let [s (str i)] (str (apply str (repeat (- w (count s)) "0")) s)) #(cl-format nil (str "~" w ",'0d") i) i w) (chk :dint (group (str i) \. 4) #(cl-format nil "~,,'.,4:d" i) i)
          (chk :x (.toString (biginteger i) 16) #(cl-format nil "~x" i) i) (chk :b (.toString (biginteger i) 2) #(cl-format nil "~b" i) i) (chk :r7 (.toString (biginteger i) 7) #(cl-format nil "~7r" i) i) (chk :at (str (when (>= i 0) "+") i) #(cl-format nil "~@d" i) i)))
      ;; english
      (let [i (pick [(ri 100) (ri 1000) (ri 1000000) (ri 2000000000)]) ones ["zero" "one" "two" "three" "four" "five" "six" "seven" "eight" "nine" "ten" "eleven" "twelve" "thirteen" "fourteen" "fifteen" "sixteen" "seventeen" "eighteen" "nineteen"] tens [nil nil "twenty" "thirty" "forty" "fifty" "sixty" "seventy" "eighty" "ninety"]
            small (fn [n] (let [h (quot n 100) r (rem n 100)] (.trim (str (when (pos? h) (str (ones h) " hundred ")) (when (pos? r) (if (< r 20) (ones r) (str (tens (quot r 10)) (when (pos? (rem r 10)) (str "-" (ones (rem r 10)))))))))))
            eng (fn [n] (if (zero? n) "zero" (clojure.string/join ", " (keep (fn [[u nm]] (let [x (rem (quot n u) 1000)] (when (pos? x) (str (small x) nm)))) [[1000000000 " billion"] [1000000 " million"] [1000 " thousand"] [1 ""]]))))]
        (chk :r (eng i) #(cl-format nil "~r" i) i)
        (let [k (inc (ri 3999)) rom (loop [k k s "" [[v r] & m :as all] [[1000 "M"] [900 "CM"] [500 "D"] [400 "CD"] [100 "C"] [90 "XC"] [50 "L"] [40 "XL"] [10 "X"] [9 "IX"] [5 "V"] [4 "IV"] [1 "I"]]] (cond (zero? k) s (>= k v) (recur (- k v) (str s r) all) :else (recur k s m)))] (chk :roman rom #(cl-format nil "~@r" k) k))
        (chk :plural (str i (if (= i 1) " cat" " cats")) #(cl-format nil "~d cat~:p" i) i)
        (chk :ord (str (eng i)) #(let [s (cl-format nil "~:r" i)] (-> s (.replaceFirst "first$" "one") (.replaceFirst "second$" "two") (.replaceFirst "third$" "three") (.replaceFirst "fifth$" "five") (.replaceFirst "eighth$" "eight") (.replaceFirst "ninth$" "nine") (.replaceFirst "twelfth$" "twelve") (.replaceFirst "tieth$" "ty") (.replaceFirst "th$" ""))) i))
      (let [xs (repeatedly (ri 5) #(ri 100)) w (inc (ri 9)) s (apply str (repeat (ri 12) "x"))]
        (chk :list (clojure.string/join ", " xs) #(cl-format nil "~{~a~^, ~}" xs) xs) (chk :pad (str s (apply str (repeat (- w (count s)) " "))) #(cl-format nil (str "~" w "a") s) s w) (chk :padl (str (apply str (repeat (- w (count s)) " ")) s) #(cl-format nil (str "~" w "@a") s) s w)
        (chk :center true #(let [r (cl-format nil (str "~" (+ 12 w) ":@<~a~>") s)] (and (= (count r) (+ 12 w)) (= (.trim ^String r) s))) s w) (chk :case ["Abc Def" "ABC DEF" "abc def"] #(mapv (fn [f] (cl-format nil f "abc DEF")) ["~:(~a~)" "~:@(~a~)" "~(~a~)"])))))
  (println @n (update-vals @bad count)) (doseq [[k v] @bad] (println k) (run! println (take 4 (sort-by (comp count pr-str) v)))))
