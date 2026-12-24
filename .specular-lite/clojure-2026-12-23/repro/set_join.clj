;; 39. clojure.set/join with a key map: which relation wins for another common attribute depends on the sizes of the two sets
(println (clojure-version))
(require '[clojure.set :as set])
(def orders #{{:order 1 :customer 7 :name "order one"}})
(def customers #{{:id 7 :name "Ann"}})
(println "one customer in the table :" (set/join orders customers {:customer :id}))
(println "two orders in the table   :" (filter #(= 1 (:order %)) (set/join (conj orders {:order 2 :customer 8 :name "order two"}) customers {:customer :id})))
(println "two customers in the table:" (set/join orders (conj customers {:id 8 :name "Bob"}) {:customer :id}))
