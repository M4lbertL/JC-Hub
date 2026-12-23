// 15 original speaking lessons. Each chapter has three progressively harder speaking lessons.
// Text is the required script, not an exhaustive set of acceptable conversational answers.
const SPEECH_LEVELS=['Beginner','Intermediate','Advanced'];
const SPEECH_UNITS=[
[
['Vowels and syllable blocks','Speak the whole syllable shown. Keep vowels distinct.','아|a sound;어|eo sound;오|o sound;우|u sound;가|ga syllable;나|na syllable'],
['Consonant contrasts','Compare plain, aspirated and tense consonants. Listen to each syllable. Recognition alone may confuse these sounds.','가|plain g/k;카|aspirated k;까|tense k;다|plain d/t;타|aspirated t;따|tense t'],
['Final sounds and connected reading','Read the whole phrase naturally. Notice changes at syllable boundaries rather than pronouncing every letter separately.','책을 읽어요.|I read a book.;밥을 먹어요.|I eat rice.;꽃이 피어요.|Flowers bloom.;옷을 입어요.|I put on clothes.']
],[
['Greetings and introductions','Use the polite style when meeting someone.','안녕하세요.|Hello.;감사합니다.|Thank you.;저는 학생이에요.|I am a student.;만나서 반가워요.|Nice to meet you.'],
['Conversation and clarification','Ask the speaker for help and repeat naturally.','이름이 뭐예요?|What is your name?;어디에서 왔어요?|Where are you from?;천천히 말해 주세요.|Please speak slowly.;다시 한번 말해 주세요.|Please say it once more.'],
['Personal introduction','Read one complete idea at a time, without a pause after every syllable.','안녕하세요. 저는 캐나다에서 왔어요.|Hello. I am from Canada.;한국어를 배우고 있어요. 아직 잘 못하지만 열심히 공부하고 있어요.|I am learning Korean. I am not very good yet, but I am studying hard.;처음 뵙겠습니다. 만나서 정말 반갑습니다.|How do you do? I am very pleased to meet you.']
],[
['Numbers and everyday words','Practise both Korean number systems in context.','한 시|One o’clock;두 잔|Two cups;삼천 원|Three thousand won;물 주세요.|Water, please.'],
['Ordering and time','Read each short request in a polite voice.','커피 한 잔 주세요.|One cup of coffee, please.;지금 몇 시예요?|What time is it now?;저녁 일곱 시에 만나요.|Let us meet at seven in the evening.;이 음식은 얼마예요?|How much is this food?'],
['Restaurant role-play','Imagine ordering at a restaurant. Read each complete request.','김치찌개 하나하고 밥 두 공기 주세요.|One kimchi stew and two bowls of rice, please.;매운 음식을 잘 못 먹어서 덜 맵게 해 주실 수 있어요?|I cannot eat very spicy food. Could you make it less spicy?;계산할 때 카드로 결제해도 돼요?|Can I pay by card when checking out?']
],[
['Simple sentences','Read the whole sentence. The verb usually comes at the end.','저는 학생이에요.|I am a student.;물을 마셔요.|I drink water.;집에 가요.|I go home.;시간이 있어요.|I have time.'],
['Past, future and preferences','Use the ending to express time and intention.','어제 책을 읽었어요.|I read a book yesterday.;내일 친구를 만날 거예요.|I will meet a friend tomorrow.;한국어를 더 잘하고 싶어요.|I want to be better at Korean.;오늘은 집에서 쉴 거예요.|I will rest at home today.'],
['Joined sentences','Read clauses as meaningful groups. Notice the linking endings.','일이 끝나면 집에 가서 저녁을 먹을 거예요.|When work finishes, I will go home and eat dinner.;어제는 피곤했지만 한국어를 조금 공부했어요.|I was tired yesterday, but I studied a little Korean.;시간이 있으면 친구와 카페에 가고 싶어요.|If I have time, I want to go to a café with a friend.']
],[
['Useful travel phrases','Start with requests you can use immediately.','화장실이 어디예요?|Where is the restroom?;지하철역이 어디예요?|Where is the subway station?;이거 얼마예요?|How much is this?;도와주세요.|Please help me.'],
['Directions and daily routines','Speak naturally in realistic situations.','길을 잃었어요. 도와주세요.|I am lost. Please help me.;오른쪽으로 가면 돼요?|Should I go to the right?;매일 아침 일찍 일어나요.|I get up early every morning.;오늘 날씨가 추워요.|The weather is cold today.'],
['Travel scenarios','Read these longer scripted requests. Focus on clarity and appropriate pauses.','실례합니다. 서울역에 가려면 어느 지하철을 타야 하나요?|Excuse me. Which subway should I take to get to Seoul Station?;이 근처에 걸어서 갈 수 있는 식당이 있나요?|Is there a restaurant nearby that I can walk to?;예약을 했는데 조금 늦을 것 같아요. 시간을 바꿀 수 있을까요?|I made a reservation, but I think I will be a little late. Could I change the time?']
]];
const SPEECH_LESSONS=SPEECH_UNITS.flatMap((unit,i)=>unit.map(([title,tip,raw],j)=>({id:'sp-'+(i+1)+'-'+(j+1),chapter:i+1,level:SPEECH_LEVELS[j],title,tip,items:raw.split(';').map(x=>{const [ko,en]=x.split('|');return {ko,en}})})));
