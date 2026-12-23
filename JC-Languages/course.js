// Original beginner curriculum. Romanization follows Revised Romanization broadly;
// it is a reading aid, not a precise English phonetic transcription.
const rawUnits=[
["Hangul foundations",[
["Basic vowels I","A vertical line and short strokes form these vowels. ㅓ is a distinct Korean vowel, not simply English 'uh'. Listen rather than relying on the romanization.","ㅏ|a|a vowel;ㅓ|eo|eo vowel;ㅗ|o|o vowel;ㅜ|u|u vowel;ㅡ|eu|unrounded back vowel;ㅣ|i|i vowel","ㅏㅓㅗㅜㅡㅣ"],
["Basic consonants I","The sounds of ㄱ and ㄷ change with position and surrounding sounds. ㅇ is silent at the beginning of a syllable and sounds like ng at the end.","ㄱ|g/k|g or k;ㄴ|n|n sound;ㄷ|d/t|d or t;ㅁ|m|m sound;ㅇ|— / ng|silent initial or final ng","ㄱㄴㄷㅁㅇ"],
["Basic consonants II","Plain consonants are distinct from aspirated and tense consonants. ㄹ is often a tap between vowels and more l-like before a pause.","ㄹ|r/l|r or l;ㅂ|b/p|b or p;ㅅ|s|s sound;ㅈ|j|j sound;ㅎ|h|h sound","ㄹㅂㅅㅈㅎ"],
["Aspirated consonants","Aspirated consonants use a stronger puff of air. Compare the audio with the plain consonants you have already learned.","ㅋ|k|aspirated k;ㅌ|t|aspirated t;ㅍ|p|aspirated p;ㅊ|ch|aspirated ch","ㅋㅌㅍㅊ"],
["More vowels","These vowels include a y-like glide or front vowel. ㅐ and ㅔ are very similar for many contemporary speakers.","ㅑ|ya|ya vowel;ㅕ|yeo|yeo vowel;ㅛ|yo|yo vowel;ㅠ|yu|yu vowel;ㅐ|ae|ae vowel;ㅔ|e|e vowel","ㅑㅕㅛㅠㅐㅔ"],
["Syllable blocks","A written syllable has an initial consonant and a vowel. A vertical vowel sits to its right, a horizontal vowel below it. ㅇ fills the empty initial position.","가|ga|ㄱ + ㅏ;나|na|ㄴ + ㅏ;다|da|ㄷ + ㅏ;마|ma|ㅁ + ㅏ;오|o|ㅇ + ㅗ;누|nu|ㄴ + ㅜ","가나다마오누"],
["Tense consonants","Tense sounds are not simply two consecutive sounds. They are pronounced with increased tension.","ㄲ|kk|tense k;ㄸ|tt|tense t;ㅃ|pp|tense p;ㅆ|ss|tense s;ㅉ|jj|tense j",""],
["Compound vowels","Some vowel combinations have a w-like glide. ㅚ and ㅙ can sound similar to ㅞ in modern speech; practice spelling separately.","ㅘ|wa|wa vowel;ㅝ|wo|wo vowel;ㅙ|wae|wae vowel;ㅞ|we|we vowel;ㅚ|oe|oe vowel;ㅟ|wi|wi vowel;ㅢ|ui|ui vowel",""],
["Final consonants (받침)","The bottom consonant is called batchim. Many final sounds are unreleased, and several written consonants share a final sound. Pronunciation can change before the next syllable.","한|han|one (as in 한 사람);밤|bam|night;문|mun|door;책|chaek|book;밥|bap|cooked rice;꽃|kkot|flower",""],
["First real words","Read each block in order. Try the Korean first, then reveal or check the meaning.","아이|ai|child;나무|namu|tree;오이|oi|cucumber;우유|uyu|milk;바다|bada|sea;모자|moja|hat",""]
]],
["Everyday conversations",[
["Hello and thank you","Use polite everyday forms with unfamiliar adults. 안녕 is casual and is not the default greeting for strangers.","안녕하세요|annyeonghaseyo|hello (polite);감사합니다|gamsahamnida|thank you (formal polite);죄송합니다|joesonghamnida|sorry (formal polite);네|ne|yes;아니요|aniyo|no",""],
["Introducing yourself","저 is the humble/polite form of I. 저는 introduces yourself as the topic. 이에요 follows a consonant-ending noun and 예요 follows a vowel-ending noun.","저|jeo|I (polite);이름|ireum|name;저는 학생이에요|jeoneun haksaengieyo|I am a student;저는 마이클이에요|jeoneun maikeurieyo|I am Michael;만나서 반가워요|mannaseo bangawoyo|nice to meet you",""],
["People and family","Korean family terms depend on the speaker and relationship. Use these basic nouns before learning more specific kinship titles.","가족|gajok|family;친구|chingu|friend;아버지|abeoji|father;어머니|eomeoni|mother;동생|dongsaeng|younger sibling;사람|saram|person",""],
["Question words","Korean questions may use the same polite sentence ending as statements, with intonation or a question word making the question clear.","뭐|mwo|what;누구|nugu|who;어디|eodi|where;언제|eonje|when;왜|wae|why;어떻게|eotteoke|how",""],
["Useful everyday requests","주세요 is a polite request to give something. 천천히 means slowly; 다시 means again.","주세요|juseyo|please give me;물 주세요|mul juseyo|water please;천천히 말해 주세요|cheoncheonhi malhae juseyo|please speak slowly;다시 말해 주세요|dasi malhae juseyo|please say it again;잘 모르겠어요|jal moreugesseoyo|I am not sure",""]
]],
["Numbers and daily life",[
["Sino-Korean numbers 1–10","Sino-Korean numbers are used in dates, minutes, prices and many other contexts. Combine 십 with a digit for teens (십일 = eleven).","일|il|one;이|i|two;삼|sam|three;사|sa|four;오|o|five;육|yuk|six;칠|chil|seven;팔|pal|eight;구|gu|nine;십|sip|ten",""],
["Native Korean numbers","Native numbers are often used for counting objects and hours. Before counters, 하나/둘/셋/넷 become 한/두/세/네.","하나|hana|one (native);둘|dul|two (native);셋|set|three (native);넷|net|four (native);다섯|daseot|five (native);여섯|yeoseot|six (native);일곱|ilgop|seven (native);여덟|yeodeol|eight (native);아홉|ahop|nine (native);열|yeol|ten (native)",""],
["Time and dates","Use native Korean numbers for hours, Sino-Korean numbers for minutes. 시 means hour, 분 means minute.","한 시|han si|one o’clock;두 시|du si|two o’clock;삼십 분|samsip bun|thirty minutes;오늘|oneul|today;내일|naeil|tomorrow;어제|eoje|yesterday",""],
["Food and drinks","Use 음식 for food in general, and 밥 for cooked rice or a meal depending on context.","음식|eumsik|food;물|mul|water;커피|keopi|coffee;김치|gimchi|kimchi;빵|ppang|bread;밥|bap|cooked rice",""],
["Ordering food","The particle 을/를 can mark the object, but is often omitted in short conversational requests. 주세요 is enough for many simple orders.","메뉴|menyu|menu;커피 한 잔 주세요|keopi han jan juseyo|one cup of coffee please;얼마예요?|eolmayeyo?|how much is it?;맛있어요|masisseoyo|it is delicious;계산해 주세요|gyesanhae juseyo|the bill please",""]
]],
["Sentence building",[
["Topic and subject particles","은/는 mark a topic, 이/가 often mark a subject. After a consonant use 은 or 이; after a vowel use 는 or 가. They are not interchangeable in every context.","저는|jeoneun|I (topic);책은|chaegeun|the book (topic);친구가|chinguga|friend (subject);책이|chaegi|book (subject);저는 학생이에요|jeoneun haksaengieyo|I am a student",""],
["Objects and basic verbs","Korean usually places the verb at the end. 을 follows a consonant-ending object; 를 follows a vowel-ending object.","책을 읽어요|chaegeul ilgeoyo|I read a book;물을 마셔요|mureul masyeoyo|I drink water;밥을 먹어요|babeul meogeoyo|I eat rice;커피를 마셔요|keopireul masyeoyo|I drink coffee;한국어를 공부해요|hangugeoreul gongbuhaeyo|I study Korean",""],
["Polite present tense","The common polite style ends in -아요/-어요 or -해요. Dictionary verb forms often end in -다. Some stems change irregularly.","가다|gada|to go;가요|gayo|go (polite);먹다|meokda|to eat;먹어요|meogeoyo|eat (polite);하다|hada|to do;해요|haeyo|do (polite)",""],
["Locations and directions","에 can mark a destination or location of existence. 에서 often marks where an action takes place.","집|jip|home;학교|hakgyo|school;회사|hoesa|company;집에 가요|jibe gayo|I go home;학교에서 공부해요|hakgyoeseo gongbuhaeyo|I study at school;여기가 어디예요?|yeogiga eodiyeyo?|where is this place?",""],
["Negation and existence","안 before many verbs makes a negative statement. 있다 and 없다 express existence or possession, depending on context.","있어요|isseoyo|there is / have;없어요|eopseoyo|there is not / do not have;안 가요|an gayo|I do not go;안 먹어요|an meogeoyo|I do not eat;시간이 없어요|sigani eopseoyo|I have no time",""],
["Past and future","Common past forms end in -았어요/-었어요/-했어요. -(으)ㄹ 거예요 often expresses a future action or intention.","갔어요|gasseoyo|went;먹었어요|meogeosseoyo|ate;공부했어요|gongbuhaesseoyo|studied;갈 거예요|gal geoyeyo|will go;먹을 거예요|meogeul geoyeyo|will eat",""],
["Preferences and abilities","-고 싶어요 expresses wanting to do something. -(으)ㄹ 수 있어요 expresses that something is possible or one can do it.","좋아요|joayo|it is good / I like it;한국어를 좋아해요|hangugeoreul joahaeyo|I like Korean;가고 싶어요|gago sipeoyo|I want to go;할 수 있어요|hal su isseoyo|I can do it;할 수 없어요|hal su eopseoyo|I cannot do it",""]
]],
["Practical travel and situations",[
["Shopping","이거 means this thing, 저거 means that thing over there. Ask politely using 주세요 or a question.","이거|igeo|this thing;저거|jeogeo|that thing over there;가격|gagyeok|price;비싸요|bissayo|it is expensive;이거 얼마예요?|igeo eolmayeyo?|how much is this?",""],
["Getting around","Use 어디예요 to ask where something is. Directions can be expressed with 오른쪽 and 왼쪽.","지하철|jihacheol|subway;버스|beoseu|bus;화장실|hwajangsil|restroom;오른쪽|oreunjjok|right side;왼쪽|oenjjok|left side;화장실이 어디예요?|hwajangsiri eodiyeyo?|where is the restroom?",""],
["Daily routines","Review the present tense while describing what you do every day. 매일 means every day.","매일|maeil|every day;일어나요|ireonayo|get up;일해요|ilhaeyo|work;운동해요|undonghaeyo|exercise;자요|jayo|sleep;쉬어요|swieoyo|rest",""],
["Weather and seasons","Korean descriptive verbs can be used at the end of sentences without adding an English-style 'is'.","날씨|nalssi|weather;더워요|deowoyo|it is hot;추워요|chuwoyo|it is cold;비가 와요|biga wayo|it is raining;눈이 와요|nuni wayo|it is snowing;봄|bom|spring",""],
["Conversation checkpoint","Try reading each phrase aloud without the romanization. Then check its meaning, and use it in a short role-play.","한국어를 배우고 있어요|hangugeoreul baeugo isseoyo|I am learning Korean;영어 할 수 있어요?|yeongeo hal su isseoyo?|can you speak English?;도와주세요|dowajuseyo|please help me;괜찮아요|gwaenchanayo|it is okay;또 만나요|tto mannayo|see you again",""]
]]
];
const COURSE=rawUnits.map(([title,items],i)=>({title,id:i+1,lessons:items.map(([title,note,rows,writing],j)=>({id:`${i+1}-${j+1}`,title,note,writing:[...writing],items:rows.split(';').map(r=>{const [ko,rom,en]=r.split('|');return {ko,rom,en}})}))}));
const LESSONS=COURSE.flatMap(u=>u.lessons);
const WORDS=[...new Map(LESSONS.flatMap(l=>l.items).filter(x=>x.ko.length>1).map(x=>[x.ko,x])).values()];
