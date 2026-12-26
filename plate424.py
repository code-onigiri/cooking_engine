from trial424 import base,sauce,honey,FLAKE,Liquid,soak,response,save,eat,digest,Parcel
from soak424 import rest_on_plate


def main():
    rows=[];plates=[]
    for name,s,fluid in [('broth',sauce([('jp17019',60000)],60),Liquid(.001)),
                         ('milk',sauce([('milk',60000)]),Liquid(.002)),
                         ('thick',sauce([('jp17019',60000)],60),Liquid(.1))]:
        original=base('jp01079')
        p,_,_,m=soak(original,s,FLAKE,fluid,1,1)
        for seconds in (0,5,30,60,180,300):
            q=rest_on_plate(Parcel.load(p.save()),FLAKE,fluid,seconds)
            film=q.cells[q.face].stock.mass() if q.cells[q.face].region=='film' else 0
            food=eat(q,mechanics=True)
            plates.append(food)
            rows.append(dict(liquid=name,seconds=seconds,mass_mg=q.stock().mass(),film_mg=film,
                absorbed_mg=q.stock().mass()-original.stock().mass()-film,
                force_ratio=sum(response(q.cells[k]).force for k in original.cells)/sum(response(c).force for c in original.cells.values()),
                bite_N=food['meal']['bites'][3]['threshold_N']))
    digest(plates)
    save('plate424.csv',rows)
    save('honey424.csv',[dict(C=t,observed=v,predicted=honey(t).mu,error_pct=100*(honey(t).mu/v-1))
        for t,v in [(22,10.68),(24,8.1564),(26,6.3036),(28,4.9172),(32,3.0752),(34,2.4552),(36,1.9836),(38,1.62)]])


if __name__=='__main__':main()
