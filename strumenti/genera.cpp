// Generatore di rompicapo. Ogni puzzle e' accettato solo se risolto da regole logiche corrette (quindi soluzione unica);
// per "percorso" l'unicita' e' provata con ricerca completa.
#include <bits/stdc++.h>
using namespace std;
typedef unsigned long long u64; typedef unsigned __int128 u128;
mt19937_64 R; int rnd(int n){return (int)(R()%n);}
template<class T> void shuf(vector<T>&v){for(int i=v.size()-1;i>0;i--)swap(v[i],v[rnd(i+1)]);}
struct Out{int score;string js;string key;};
string q(const string&s){return "\""+s+"\"";}
string minsym(int n,function<string(function<int(int,int)>)> f){ // forma canonica sulle 8 simmetrie
  string b; for(int t=0;t<8;t++){auto m=[=](int r,int c){if(t&1)c=n-1-c;if(t&2)r=n-1-r;if(t&4)swap(r,c);return r*n+c;};string s=f(m);if(b.empty()||s<b)b=s;}return b;}

// ---------- REGINE ----------
namespace Q{
int n; int reg[81]; u128 touch[81]; 
void setup(){for(int i=0;i<n*n;i++){touch[i]=0;for(int j=0;j<n*n;j++)if(j!=i){int a=i/n,b=i%n,c=j/n,d=j%n;if(a==c||b==d||reg[i]==reg[j]||(abs(a-c)<=1&&abs(b-d)<=1))touch[i]|=(u128)1<<j;}}}
vector<u128> units(){vector<u128>u(3*n,0);for(int i=0;i<n*n;i++){u[i/n]|=(u128)1<<i;u[n+i%n]|=(u128)1<<i;u[2*n+reg[i]]|=(u128)1<<i;}return u;}
int pc(u128 x){return __builtin_popcountll((u64)x)+__builtin_popcountll((u64)(x>>64));}
int lo(u128 x){return (u64)x?__builtin_ctzll((u64)x):64+__builtin_ctzll((u64)(x>>64));}
bool prop(u128&c,const vector<u128>&U,bool sets){bool ch=true;while(ch){ch=false;
  for(auto u:U){u128 x=c&u;if(!x)return false;if(pc(x)==1){u128 y=c&~touch[lo(x)];if(y!=c){c=y;ch=true;}}}
  if(ch||!sets)continue;
  for(auto u:U){u128 x=c&u,all=~(u128)0;for(u128 t=x;t;t&=t-1)all&=touch[lo(t)];if(c&all){c&=~all;ch=true;}}
  if(ch)continue;
  for(int A=0;A<3;A++)for(int B=0;B<3;B++)if(A!=B&&(A==2||B==2))for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){u128 x=c&(U[A*n+i]|U[A*n+j]);int k=0;u128 cov=0;for(int b=0;b<n;b++)if(x&U[B*n+b]){k++;cov|=U[B*n+b];}
    if(k<2)return false;if(k==2){u128 y=c&(~cov|x);if(y!=c){c=y;ch=true;}}}
 }return true;}
int solve(){setup();auto U=units();u128 c=0;for(int i=0;i<n*n;i++)c|=(u128)1<<i;int s=0;while(true){if(!prop(c,U,true))return -1;if(pc(c)==n)return s;u128 rem=0;for(u128 t=c;t;t&=t-1){int i=lo(t);u128 d=c&~touch[i];if(!prop(d,U,false))rem|=(u128)1<<i;}if(!rem)return -1;c&=~rem;s++;}}
bool alt(vector<int>&p,const vector<int>&sol,int r,int uc,int ur){if(r==n)return p!=sol;vector<int>o(n);iota(o.begin(),o.end(),0);shuf(o);for(int c:o){if(uc>>c&1||ur>>reg[r*n+c]&1)continue;if(r&&abs(p[r-1]-c)<2)continue;p[r]=c;if(alt(p,sol,r+1,uc|1<<c,ur|1<<reg[r*n+c]))return true;}return false;}
bool conn(int g){int s=-1,t=0;for(int i=0;i<n*n;i++)if(reg[i]==g){s=i;t++;}if(s<0)return false;vector<int>st{s};set<int>v{s};while(st.size()){int x=st.back();st.pop_back();int r=x/n,c=x%n;for(auto[a,b]:{pair{r-1,c},{r+1,c},{r,c-1},{r,c+1}})if(a>=0&&b>=0&&a<n&&b<n&&reg[a*n+b]==g&&v.insert(a*n+b).second)st.push_back(a*n+b);}return (int)v.size()==t;}
bool gen(int tier,Out&o){n=7+tier;vector<int>p(n);iota(p.begin(),p.end(),0);while(true){shuf(p);bool ok=true;for(int i=1;i<n;i++)if(abs(p[i]-p[i-1])<2)ok=false;if(ok)break;}
  fill(reg,reg+81,-1);for(int i=0;i<n;i++)reg[i*n+p[i]]=i;vector<double>w(n);for(auto&x:w)x=0.2+(rnd(100)/100.0)*(rnd(100)/100.0)*2;
  auto nb=[&](int x){vector<int>v;int r=x/n,c=x%n;if(r)v.push_back(x-n);if(r<n-1)v.push_back(x+n);if(c)v.push_back(x-1);if(c<n-1)v.push_back(x+1);return v;};
  int left=n*n-n;while(left){int x=rnd(n*n);if(reg[x]>=0)continue;auto v=nb(x);int y=v[rnd(v.size())];if(reg[y]<0||rnd(1000)/1000.0*2.2>w[reg[y]])continue;reg[x]=reg[y];left--;}
  for(int it=0;it<150;it++){vector<int>a(n);if(!alt(a,p,0,0,0)){int s=solve();if(s<0)return false;if(tier==0&&s>0)return false;if(tier==1&&s>1)return false;if(tier==2&&(s<1||s>4))return false;
      int big=0,one=0;for(int g=0;g<n;g++){int k=count(reg,reg+n*n,g);big=max(big,k);one+=k==1;}if(one>1+(tier==0)||big>n*n*45/100)return false;
      string rs,ss;for(int i=0;i<n*n;i++)rs+=char('A'+reg[i]);for(int x:p)ss+=char('0'+x);
      o.score=s*10+one*-2;o.js="{\"n\":"+to_string(n)+",\"r\":"+q(rs)+",\"s\":"+q(ss)+"}";
      o.key=minsym(n,[&](auto m){string t;map<int,char>mp;for(int r=0;r<n;r++)for(int c=0;c<n;c++){int g=reg[m(r,c)];if(!mp.count(g)){char z='A'+mp.size();mp[g]=z;}t+=mp[g];}return t;});return true;}
    vector<int>rs;for(int r=0;r<n;r++)if(a[r]!=p[r])rs.push_back(r);bool done=false;shuf(rs);for(int r:rs){int x=r*n+a[r];int old=reg[x];auto v=nb(x);shuf(v);for(int y:v)if(reg[y]!=old){reg[x]=reg[y];if(conn(old)){done=true;break;}reg[x]=old;}if(done)break;}if(!done)return false;}
  return false;}
}
// ---------- SOLE E LUNA ----------
namespace T{
int n;struct P{int g[64],h[64],v[64];}; // -1 vuoto; h/v: 0 nulla 1 '=' 2 'x'
bool okline(int m,int*l,int*sg){for(int i=0;i<n;i++)if(l[i]>=0&&l[i]!=(m>>i&1))return false;for(int i=0;i+1<n;i++){bool d=(m>>i&1)!=(m>>(i+1)&1);if((sg[i]==1&&d)||(sg[i]==2&&!d))return false;}return true;}
vector<int>L;void init(){L.clear();for(int m=0;m<1<<n;m++){if(__builtin_popcount(m)*2!=n)continue;bool ok=true;for(int i=0;i+2<n;i++){int t=m>>i&7;if(t==0||t==7)ok=false;}if(ok)L.push_back(m);}}
int local(int*l,int*s){int ch=0;auto st=[&](int i,int x){if(l[i]<0){l[i]=x;ch=1;}};for(int i=0;i+1<n;i++)if(s[i]){int f=s[i]==2;if(l[i]>=0)st(i+1,l[i]^f);if(l[i+1]>=0)st(i,l[i+1]^f);}
  for(int i=0;i+2<n;i++){if(l[i]>=0&&l[i]==l[i+1])st(i+2,!l[i]);if(l[i+1]>=0&&l[i+1]==l[i+2])st(i,!l[i+1]);if(l[i]>=0&&l[i]==l[i+2])st(i+1,!l[i]);
    if(s[i]==1&&l[i+2]>=0)st(i,!l[i+2]);if(s[i+1]==1&&l[i]>=0)st(i+1,!l[i]);}
  for(int x=0;x<2;x++){int k=0;for(int i=0;i<n;i++)k+=l[i]==x;if(k*2==n)for(int i=0;i<n;i++)st(i,!x);}return ch;}
int full(int*l,int*s){int a=~0,o=0;for(int m:L)if(okline(m,l,s)){a&=m;o|=m;}int ch=0;for(int i=0;i<n;i++)if(l[i]<0){if(a>>i&1&&o>>i&1){l[i]=1;ch=1;}else if(!(o>>i&1)&&!(a>>i&1)){l[i]=0;ch=1;}}return ch;}
int solve(P p,bool f){int sc=0;while(true){int ch=0;for(int t=0;t<2&&!ch;t++){if(t&&!f)break;for(int i=0;i<2*n;i++){int l[8],s[8]={0},b[8];for(int j=0;j<n;j++){int c=i<n?i*n+j:j*n+i-n;l[j]=b[j]=p.g[c];if(j+1<n)s[j]=i<n?p.h[c]:p.v[c];}
     if(t?full(l,s):local(l,s)){ch=1;if(t)sc++;for(int j=0;j<n;j++)if(b[j]<0&&l[j]>=0)p.g[i<n?i*n+j:j*n+i-n]=l[j];if(t)break;}}}
   if(!ch){for(int i=0;i<n*n;i++)if(p.g[i]<0)return -1;return sc;}}}
bool fill_(int r,int*g){if(r==n)return true;auto o=L;shuf(o);for(int m:o){for(int j=0;j<n;j++)g[r*n+j]=m>>j&1;bool ok=true;for(int c=0;c<n&&ok;c++){int k=0;for(int i=0;i<=r;i++)k+=g[i*n+c];if(k*2>n||(r+1-k)*2>n)ok=false;if(r>=2&&g[r*n+c]==g[r*n-n+c]&&g[r*n+c]==g[r*n-2*n+c])ok=false;}if(ok&&fill_(r+1,g))return true;}return false;}
bool gen(int tier,Out&o){n=tier==2?8:6;init();P p;int s[64];fill_(0,s);memset(&p,0,sizeof p);for(int i=0;i<n*n;i++)p.g[i]=s[i];
  vector<int>e;for(int i=0;i<n*n;i++){if(i%n<n-1)e.push_back(i);if(i/n<n-1)e.push_back(i+100);}shuf(e);int ns=tier==0?6+rnd(4):tier==1?6+rnd(5):10+rnd(7);e.resize(ns);
  for(int x:e){int i=x%100;if(x<100)p.h[i]=s[i]==s[i+1]?1:2;else p.v[i]=s[i]==s[i+n]?1:2;}
  vector<int>c(n*n);iota(c.begin(),c.end(),0);shuf(c);bool f=tier>0;for(int i:c){int k=p.g[i];p.g[i]=-1;if(solve(p,f)<0)p.g[i]=k;}
  if(tier)for(int x:e){int i=x%100;int&z=x<100?p.h[i]:p.v[i];int k=z;z=0;if(solve(p,f)<0)z=k;}
  else {int ex=2+rnd(3);for(int i:c)if(ex&&p.g[i]<0){p.g[i]=s[i];ex--;}}
  int sc=solve(p,true),gv=0;if(tier&&(solve(p,false)>=0))return false;if(tier==2&&sc<4)return false;for(int i=0;i<n*n;i++)gv+=p.g[i]>=0;
  string G,H,V,S;for(int i=0;i<n*n;i++){G+=".01"[p.g[i]+1];H+=".=x"[p.h[i]];V+=".=x"[p.v[i]];S+=char('0'+s[i]);}
  o.score=sc*10-gv;o.js="{\"n\":"+to_string(n)+",\"g\":"+q(G)+",\"h\":"+q(H)+",\"v\":"+q(V)+",\"s\":"+q(S)+"}";
  o.key=minsym(n,[&](auto m){string b;for(int fl=0;fl<2;fl++){string t;for(int r=0;r<n;r++)for(int c=0;c<n;c++){int a=m(r,c);t+=p.g[a]<0?'.':char('0'+(p.g[a]^fl));auto E=[&](int b2){int lo=min(a,b2);return char('a'+(abs(a-b2)==1?p.h[lo]:p.v[lo]));};if(c+1<n)t+=E(m(r,c+1));if(r+1<n)t+=E(m(r+1,c));}if(b.empty()||t<b)b=t;}return b;});return true;}
}
// ---------- PERCORSO ----------
namespace Z{
int n,N,num[64],last;bool wr[64],wd[64];vector<int>adj[64];long nodes,lim;vector<int>cur,found;int cnt;const vector<int>*mainp;
void build(){for(int i=0;i<N;i++){adj[i].clear();}for(int i=0;i<N;i++){if(i%n<n-1&&!wr[i]){adj[i].push_back(i+1);adj[i+1].push_back(i);}if(i/n<n-1&&!wd[i]){adj[i].push_back(i+n);adj[i+n].push_back(i);}}}
void dfs(int x,u64 vis,int nx,int endc){if(cnt>=1||nodes>lim)return;nodes++;cur.push_back(x);
  if((int)cur.size()==N){if(cur!=*mainp){cnt++;found=cur;}cur.pop_back();return;}
  u64 fr=~vis&(N==64?~0ull:(1ull<<N)-1);bool ok=true;for(u64 t=fr;t&&ok;t&=t-1){int c=__builtin_ctzll(t),k=0;for(int y:adj[c])k+=(fr>>y&1)||y==x;if(k<(c==endc?1:2))ok=false;}
  if(ok){u64 s=0,f=0;for(int y:adj[x])if(fr>>y&1){f=1ull<<y;break;}while(f){int c=__builtin_ctzll(f);f&=f-1;s|=1ull<<c;for(int y:adj[c])if((fr>>y&1)&&!(s>>y&1))f|=1ull<<y;}if(s!=fr)ok=false;}
  if(ok)for(int y:adj[x])if(fr>>y&1){int k=num[y];if(k&&k!=nx)continue;if(k==last&&(int)cur.size()!=N-1)continue;dfs(y,vis|1ull<<y,nx+(k?1:0),endc);}
  cur.pop_back();}
bool alt(const vector<int>&p){cnt=0;nodes=0;cur.clear();mainp=&p;build();dfs(p[0],1ull<<p[0],2,p[N-1]);return cnt>0;}
bool gen(int tier,Out&o){n=tier==0?6:tier==1?(rnd(2)?6:7):(rnd(3)?7:8);N=n*n;lim=400000;vector<int>p;for(int r=0;r<n;r++)for(int c=0;c<n;c++)p.push_back(r*n+(r%2?n-1-c:c));
  for(int it=0;it<N*25;it++){if(rnd(2))reverse(p.begin(),p.end());int x=p[0],r=x/n,c=x%n;vector<int>v;if(r)v.push_back(x-n);if(r<n-1)v.push_back(x+n);if(c)v.push_back(x-1);if(c<n-1)v.push_back(x+1);int y=v[rnd(v.size())];int k=find(p.begin(),p.end(),y)-p.begin();reverse(p.begin(),p.begin()+k);}
  memset(num,0,sizeof num);memset(wr,0,sizeof wr);memset(wd,0,sizeof wd);last=tier==0?8+rnd(4):tier==1?7+rnd(4):6+rnd(6);
  set<int>pos{0,N-1};while((int)pos.size()<last){int a=1+rnd(N-2);if(!pos.count(a-1)&&!pos.count(a+1))pos.insert(a);}int k=1;for(int a:pos)num[p[a]]=k++;
  vector<int>at(N);for(int i=0;i<N;i++)at[p[i]]=i;int maxw=tier==0?6:tier==1?9:14,w=0;
  while(alt(p)){if(++w>maxw)return false;vector<pair<int,int>>e;for(int i=0;i+1<N;i++){int a=found[i],b=found[i+1];if(abs(at[a]-at[b])!=1)e.push_back({min(a,b),max(a,b)});}auto[a,b]=e[rnd(e.size())];(b-a==1?wr:wd)[a]=true;}
  if(nodes>lim)return false;
  for(int i=0;i<N;i++)for(bool*W:{wr,wd})if(W[i]){W[i]=false;if(alt(p)||nodes>lim)W[i]=true;else w--;}
  if(alt(p)||nodes>lim)return false;
  string ns,ws,ps;for(int i=0;i<N;i++){ns+=(i?",":"")+to_string(num[i]);ws+=char('0'+wr[i]+2*wd[i]);ps+=(i?",":"")+to_string(p[i]);}
  o.score=(int)(100*log((double)nodes));if(tier==1&&n==7)o.score+=60;if(tier==2&&n==8)o.score+=60;
  o.js="{\"n\":"+to_string(n)+",\"c\":["+ns+"],\"w\":"+q(ws)+",\"s\":["+ps+"]}";
  o.key=minsym(n,[&](auto m){string t;for(int r=0;r<n;r++)for(int c=0;c<n;c++)t+=char('A'+num[m(r,c)]);return t;});return true;}
}
// ---------- MINI SUDOKU ----------
namespace S{
int box(int i){return (i/6)/2*2+(i%6)/3;}vector<vector<int>>U;vector<int>pr[36];void init(){if(U.size())return;U.resize(18);for(int i=0;i<36;i++){U[i/6].push_back(i);U[6+i%6].push_back(i);U[12+box(i)].push_back(i);}for(int i=0;i<36;i++)for(int j=0;j<36;j++)if(i!=j&&(i/6==j/6||i%6==j%6||box(i)==box(j)))pr[i].push_back(j);}
bool sing(array<int,36>&c){bool ch=true;while(ch){ch=false;for(int i=0;i<36;i++){if(!c[i])return false;if(__builtin_popcount(c[i])==1)for(int j:pr[i])if(c[j]&c[i]){c[j]&=~c[i];ch=true;if(!c[j])return false;}}
  for(auto&u:U)for(int d=0;d<6;d++){int k=0,w=0;for(int i:u)if(c[i]>>d&1){k++;w=i;}if(!k)return false;if(k==1&&c[w]!=1<<d){c[w]=1<<d;ch=true;}}}return true;}
bool adv(array<int,36>&c){bool ch=false;for(auto&a:U)for(auto&b:U)if(&a!=&b)for(int d=0;d<6;d++){int k=0,in=0;for(int i:a)if(c[i]>>d&1){k++;in+=count(b.begin(),b.end(),i);}if(k&&k==in)for(int i:b)if(!count(a.begin(),a.end(),i)&&c[i]>>d&1){c[i]&=~(1<<d);ch=true;}}
  for(auto&u:U)for(int x=0;x<6;x++)for(int y=x+1;y<6;y++){int m=c[u[x]]|c[u[y]];if(__builtin_popcount(m)==2&&c[u[x]]&&c[u[y]])for(int z=0;z<6;z++)if(z!=x&&z!=y&&c[u[z]]&m){c[u[z]]&=~m;ch=true;}}return ch;}
int solve(const array<int,36>&g,int lv){array<int,36>c;for(int i=0;i<36;i++)c[i]=g[i]?1<<(g[i]-1):63;int s=0;while(true){if(!sing(c))return -1;bool d=true;for(int x:c)d&=__builtin_popcount(x)==1;if(d)return s;if(lv&&adv(c)){s++;continue;}return -1;}}
bool fil(int i,array<int,36>&g){if(i==36)return true;vector<int>o{1,2,3,4,5,6};shuf(o);for(int d:o){bool ok=true;for(int j:pr[i])if(g[j]==d)ok=false;if(!ok)continue;g[i]=d;if(fil(i+1,g))return true;g[i]=0;}return false;}
bool gen(int tier,Out&o){init();array<int,36>s{};fil(0,s);auto g=s;vector<int>c(36);iota(c.begin(),c.end(),0);shuf(c);for(int i:c){int k=g[i];g[i]=0;if(solve(g,tier==2)<0)g[i]=k;}
  if(tier==0){int ex=3+rnd(3);for(int i:c)if(ex&&!g[i]){g[i]=s[i];ex--;}}int gv=0;for(int x:g)gv+=x>0;if(tier==1&&gv>10)return false;if(tier==2&&solve(g,0)>=0)return false;
  string G,A;for(int i=0;i<36;i++){G+=g[i]?char('0'+g[i]):'.';A+=char('0'+s[i]);}o.score=max(0,solve(g,1))*10-gv*3;o.js="{\"n\":6,\"g\":"+q(G)+",\"s\":"+q(A)+"}";
  string b;for(int t=0;t<4;t++){string z;map<int,char>m;for(int i=0;i<36;i++){int r=i/6,cc=i%6;if(t&1)r=5-r;if(t&2)cc=5-cc;int x=g[r*6+cc];if(!x)z+='.';else{if(!m.count(x)){char k='1'+m.size();m[x]=k;}z+=m[x];}}if(b.empty()||z<b)b=z;}o.key=b;return true;}
}
// ---------- RETTANGOLI ----------
namespace K{
int n;struct Re{int r,c,h,w;u128 m;};u128 mk(int r,int c,int h,int w){u128 m=0;for(int i=r;i<r+h;i++)for(int j=c;j<c+w;j++)m|=(u128)1<<(i*n+j);return m;}
typedef vector<vector<Re>> St;
bool prop(St&s){bool ch=true;while(ch){ch=false;int K=s.size();vector<u128>a(K),o(K);for(int i=0;i<K;i++){if(s[i].empty())return false;a[i]=~(u128)0;o[i]=0;for(auto&x:s[i]){a[i]&=x.m;o[i]|=x.m;}}
   u128 one=0,two=0;for(int i=0;i<K;i++){two|=one&o[i];one|=o[i];}for(int i=0;i<n*n;i++)if(!(one>>i&1))return false;u128 uniq=one&~two;
   u128 A=0;for(auto x:a)A|=x;for(int i=0;i<K;i++){u128 need=o[i]&uniq,bad=0;for(int j=0;j<K;j++)if(j!=i)bad|=a[j];size_t z=s[i].size();s[i].erase(remove_if(s[i].begin(),s[i].end(),[&](Re&x){return (x.m&bad)||((x.m&need)!=need);}),s[i].end());if(s[i].size()!=z)ch=true;}}return true;}
int solve(St s){int sc=0;while(true){if(!prop(s))return -1;bool d=true;for(auto&x:s)d&=x.size()==1;if(d)return sc;vector<pair<int,int>>rem;for(size_t i=0;i<s.size();i++)if(s[i].size()>1)for(size_t j=0;j<s[i].size();j++){St t=s;t[i]={s[i][j]};if(!prop(t))rem.push_back({(int)i,(int)j});}if(rem.empty())return -1;reverse(rem.begin(),rem.end());for(auto[i,j]:rem)s[i].erase(s[i].begin()+j);sc++;}}
bool gen(int tier,Out&o){n=tier==0?6:tier==1?7:(rnd(2)?8:9);u128 used=0;vector<Re>v;int one=0;for(int i=0;i<n*n;i++)if(!(used>>i&1)){vector<Re>c;for(int h=1;h<=n;h++)for(int w=1;w<=n;w++)if(h*w<=9+tier&&i/n+h<=n&&i%n+w<=n&&max(h,w)<=6){u128 m=mk(i/n,i%n,h,w);if(!(m&used)){int t=h*w==1?0:min(h,w)>1?4:h*w<=4?2:1;while(t--)c.push_back({i/n,i%n,h,w,m});}}
    if(c.empty())return false;auto x=c[rnd(c.size())];if(x.h*x.w==1)return false;used|=x.m;v.push_back(x);}
  vector<int>cl(n*n,0);vector<int>ps;for(auto&x:v){int p=(x.r+rnd(x.h))*n+x.c+rnd(x.w);cl[p]=x.h*x.w;ps.push_back(p);}
  St s;for(size_t k=0;k<v.size();k++){int A=cl[ps[k]],r=ps[k]/n,c=ps[k]%n;u128 oth=0;for(int p:ps)if(p!=ps[k])oth|=(u128)1<<p;vector<Re>L;for(int h=1;h<=n;h++)if(A%h==0&&A/h<=n){int w=A/h;for(int a=max(0,r-h+1);a<=r&&a+h<=n;a++)for(int b=max(0,c-w+1);b<=c&&b+w<=n;b++){u128 m=mk(a,b,h,w);if(!(m&oth))L.push_back({a,b,h,w,m});}}s.push_back(L);}
  int sc=solve(s);if(sc<0||(tier==0&&sc)||(tier==1&&sc>1)||(tier==2&&(sc<1||sc>5)))return false;int amb=0;for(auto&x:s)amb+=x.size();
  string C,T;for(int i=0;i<n*n;i++)C+=(i?",":"")+to_string(cl[i]);for(size_t k=0;k<v.size();k++)T+=(k?",[":"[")+to_string(v[k].r)+","+to_string(v[k].c)+","+to_string(v[k].h)+","+to_string(v[k].w)+"]";
  o.score=sc*100+amb;o.js="{\"n\":"+to_string(n)+",\"c\":["+C+"],\"s\":["+T+"]}";o.key=minsym(n,[&](auto m){string t;for(int r=0;r<n;r++)for(int c=0;c<n;c++)t+=char('A'+cl[m(r,c)]);return t;});return true;}
}
// ---------- PONTI ----------
namespace H{
struct E{int a,b;};int n;vector<int>is,kk;vector<E>ed;vector<vector<int>>inc,crs;
int mn(int d){return __builtin_ctz(d);}int mx(int d){return 31-__builtin_clz(d);}
bool con(const vector<int>&d){int K=is.size();vector<int>f(K),g(K);iota(f.begin(),f.end(),0);g=f;function<int(vector<int>&,int)>F=[&](vector<int>&p,int x){while(p[x]!=x)x=p[x]=p[p[x]];return x;};for(size_t e=0;e<ed.size();e++){if(mx(d[e]))f[F(f,ed[e].a)]=F(f,ed[e].b);if(mn(d[e]))g[F(g,ed[e].a)]=F(g,ed[e].b);}
  for(int i=0;i<K;i++)if(F(f,i)!=F(f,0))return false;vector<int>open(K),sz(K);for(int i=0;i<K;i++){int s=0;for(int e:inc[i])s+=mn(d[e]);int r=F(g,i);sz[r]++;if(s<kk[i])open[r]=1;}for(int i=0;i<K;i++)if(sz[i]&&sz[i]<K&&!open[i])return false;return true;}
bool prop(vector<int>&d){bool ch=true;while(ch){ch=false;for(size_t i=0;i<is.size();i++){int lo=0,hi=0;for(int e:inc[i]){lo+=mn(d[e]);hi+=mx(d[e]);}for(int e:inc[i]){int m=0;for(int v=0;v<3;v++)if(d[e]>>v&1&&v+lo-mn(d[e])<=kk[i]&&v+hi-mx(d[e])>=kk[i])m|=1<<v;if(!m)return false;if(m!=d[e]){lo+=mn(m)-mn(d[e]);hi+=mx(m)-mx(d[e]);d[e]=m;ch=true;}}if(lo>kk[i]||hi<kk[i])return false;}
   for(size_t e=0;e<ed.size();e++)if(mn(d[e]))for(int f:crs[e])if(d[f]!=1){if(!(d[f]&1))return false;d[f]=1;ch=true;}}return con(d);}
int solve(vector<int>*res=nullptr){vector<int>d(ed.size(),7);int sc=0;while(true){if(!prop(d))return -1;bool ok=true;for(int x:d)ok&=__builtin_popcount(x)==1;if(ok){if(res)*res=d;return sc;}bool ch=false;auto z=d;for(size_t e=0;e<d.size();e++)if(__builtin_popcount(d[e])>1)for(int v=0;v<3;v++)if(d[e]>>v&1){auto t=d;t[e]=1<<v;if(!prop(t)){z[e]&=~(1<<v);ch=true;if(!z[e])return -1;}}if(!ch)return -1;d=z;sc++;}}
bool gen(int tier,Out&o){n=7+tier;int tgt=tier==0?9+rnd(4):tier==1?13+rnd(5):18+rnd(7);vector<int>g(n*n,0);is.clear();map<pair<int,int>,int>br;int s=rnd(n*n);g[s]=1;is.push_back(s);
  for(int t=0;t<600&&(int)is.size()<tgt;t++){int a=is[rnd(is.size())];int D[4][2]={{0,1},{1,0},{0,-1},{-1,0}};auto*d=D[rnd(4)];int L=2+rnd(tier==0?3:4);int r=a/n,c=a%n;vector<int>path;bool ok=true;for(int k=1;k<=L;k++){r+=d[0];c+=d[1];if(r<0||c<0||r>=n||c>=n||g[r*n+c]){ok=false;break;}path.push_back(r*n+c);}if(!ok)continue;int e=path.back();for(auto&x:D){int rr=e/n+x[0],cc=e%n+x[1];if(rr>=0&&cc>=0&&rr<n&&cc<n&&g[rr*n+cc]==1)ok=false;}if(!ok)continue;for(int x:path)g[x]=2;g[e]=1;is.push_back(e);br[{min(a,e),max(a,e)}]=1+rnd(2);}
  if((int)is.size()<tgt)return false;sort(is.begin(),is.end());int K=is.size();map<int,int>id;for(int i=0;i<K;i++)id[is[i]]=i;
  ed.clear();for(int i=0;i<K;i++)for(int st:{1,n}){int x=is[i];while(true){if(st==1?x%n==n-1:x/n==n-1)break;x+=st;if(id.count(x)){ed.push_back({i,id[x]});break;}}}
  auto cells=[&](E e){vector<int>v;int a=is[e.a],b=is[e.b],st=b-a<n&&a/n==b/n?1:n;for(int x=a+st;x<b;x+=st)v.push_back(x);return v;};
  int M=ed.size();vector<int>sol(M);inc.assign(K,{});crs.assign(M,{});for(int e=0;e<M;e++){inc[ed[e].a].push_back(e);inc[ed[e].b].push_back(e);auto it=br.find({is[ed[e].a],is[ed[e].b]});if(it!=br.end())sol[e]=it->second;else{bool fr=true;for(int x:cells(ed[e]))fr&=g[x]==0;if(fr&&rnd(100)<45){for(int x:cells(ed[e]))g[x]=2;sol[e]=1+rnd(2);}}}
  for(int e=0;e<M;e++)for(int f=0;f<M;f++)if(e!=f){auto A=cells(ed[e]),B=cells(ed[f]);for(int x:A)if(count(B.begin(),B.end(),x)){crs[e].push_back(f);break;}}
  kk.assign(K,0);for(int e=0;e<M;e++){kk[ed[e].a]+=sol[e];kk[ed[e].b]+=sol[e];}
  int sc=solve();if(sc<0||(tier==0&&sc)||(tier==1&&(sc<1||sc>2))||(tier==2&&sc<2))return false;set<int>rr,cc;for(int x:is){rr.insert(x/n);cc.insert(x%n);}if(*rr.begin()>0||*rr.rbegin()<n-1||*cc.begin()>0||*cc.rbegin()<n-1)return false;
  string I,B;for(int i=0;i<K;i++)I+=(i?",[":"[")+to_string(is[i]/n)+","+to_string(is[i]%n)+","+to_string(kk[i])+"]";for(int e=0;e<M;e++)if(sol[e])B+=(B.size()?",[":"[")+to_string(ed[e].a)+","+to_string(ed[e].b)+","+to_string(sol[e])+"]";
  o.score=sc*100+K;o.js="{\"n\":"+to_string(n)+",\"i\":["+I+"],\"s\":["+B+"]}";map<int,int>mm;for(int i=0;i<K;i++)mm[is[i]]=kk[i];o.key=minsym(n,[&](auto m){string t;for(int r=0;r<n;r++)for(int c=0;c<n;c++){auto it=mm.find(m(r,c));t+=char('0'+(it==mm.end()?0:it->second));}return t;});return true;}
}
int main(int ac,char**av){string g=av[1];map<string,function<bool(int,Out&)>>G{{"regine",Q::gen},{"soleluna",T::gen},{"percorso",Z::gen},{"sudoku",S::gen},{"rettangoli",K::gen},{"ponti",H::gen}};
  R.seed(20261230+hash<string>{}(g)%1000);int want[3]={300,400,300};set<string>seen;ofstream f("out/"+g+".json");f<<"[\n";bool first=true;for(int t=0;t<3;t++){auto t0=chrono::steady_clock::now();vector<Out>v;long tr=0;int pool=want[t];while((int)v.size()<pool){Out o;tr++;if(G[g](t,o)&&seen.insert(o.key).second)v.push_back(o);}
    stable_sort(v.begin(),v.end(),[](auto&a,auto&b){return a.score<b.score;});for(auto&o:v){f<<(first?"":",\n")<<o.js;first=false;}
    fprintf(stderr,"%s fascia %d: %zu puzzle, %ld tentativi, score %d..%d, %.1fs\n",g.c_str(),t+1,v.size(),tr,v[0].score,v.back().score,chrono::duration<double>(chrono::steady_clock::now()-t0).count());}f<<"\n]\n";}
